package com.portalpasazera.data

import com.portalpasazera.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.time.Instant
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.math.*

data class MapPoint(val lat: Double, val lon: Double)
data class MapViewport(val south: Double, val east: Double, val north: Double, val west: Double, val zoom: Double)
data class MapSegment(
    val train: TrainService, val path: List<MapPoint>, val departure: Instant, val arrival: Instant
) {
    /** Interpolate along the provided track geometry using timetable times. */
    fun estimate(now: Instant): MapPoint? {
        if (path.size < 2 || now < departure || now > arrival || arrival <= departure) return null
        val fraction = Duration.between(departure, now).toMillis().toDouble() /
            Duration.between(departure, arrival).toMillis()
        val lengths = path.zipWithNext { a, b ->
            hypot(b.lat - a.lat, (b.lon - a.lon) * cos(Math.toRadians(a.lat)))
        }
        var remaining = lengths.sum() * fraction.coerceIn(0.0, 1.0)
        for (i in lengths.indices) {
            if (lengths[i] > 0 && remaining <= lengths[i]) {
                val f = remaining / lengths[i]
                val a = path[i]; val b = path[i + 1]
                return MapPoint(a.lat + (b.lat-a.lat)*f, a.lon + (b.lon-a.lon)*f)
            }
            remaining -= lengths[i]
        }
        return path.last()
    }
}

object MapTrips {
    suspend fun historySamples(): List<Pair<Long, Int>> = withContext(Dispatchers.IO) {
        val request = Request.Builder().url("https://portal4u-api.smothhg.workers.dev/v1/history").build()
        radarClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use emptyList()
            val rows = JSONArray(response.body?.string() ?: "[]")
            (0 until rows.length()).mapNotNull { i ->
                val row = rows.optJSONArray(i) ?: return@mapNotNull null
                val time = row.optLong(0, -1)
                val count = row.optInt(1, -1)
                if (time > 0 && count >= 0) time to count else null
            }
        }
    }
    private val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()

    private val radarClient = client.newBuilder().callTimeout(7, TimeUnit.SECONDS).build()

    suspend fun fetch(view: MapViewport, overview: Boolean = view.zoom <= 8): List<MapSegment> {
        if (overview && (view.north + view.south)/2 in 49.0..54.9 &&
            (view.east + view.west)/2 in 14.1..24.15) {
            portalSnapshot()?.let { return it }
        }
        return fetchWindow(view, 1800)
    }

    // At zoom 6 MOTIS omits regional trains. Keep the national snapshot small in time instead.
    suspend fun radarSnapshot(): List<MapSegment> =
        portalSnapshot() ?: fetchWindow(MapViewport(49.0, 24.15, 54.9, 14.1, 8.0), 180)

    private suspend fun portalSnapshot(): List<MapSegment>? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("https://portal4u-api.smothhg.workers.dev/v1/radar").build()
            radarClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = org.json.JSONObject(response.body!!.string())
                val now = Instant.now()
                if (now.epochSecond - root.getLong("at") !in -30L..180L) return@use null
                val rows = root.getJSONArray("trains")
                val segments = JSONArray()
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val trip = org.json.JSONObject().put("tripId", row.getString("id"))
                        .put("displayName", row.optString("name").takeUnless { it == "null" })
                        .put("routeShortName", row.optString("routeShortName").takeUnless { it == "null" })
                    for (field in listOf("departure", "arrival")) {
                        row.put(field, Instant.ofEpochSecond(row.getLong(field)).toString())
                    }
                    segments.put(row.put("trips", JSONArray().put(trip)))
                }
                parse(segments).filter { it.departure <= now && now < it.arrival }.ifEmpty { null }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null // The existing MOTIS path handles fallback and offline state.
        }
    }

    private suspend fun fetchWindow(view: MapViewport, seconds: Long): List<MapSegment> = withContext(Dispatchers.IO) {
        // MOTIS can misread subsecond query bounds and return a different service day.
        val now = Instant.ofEpochSecond(Instant.now().epochSecond)
        val url = (BuildConfig.SCHEDULE_API_BASE_URL.trimEnd('/') + "/api/v6/map/trips").toHttpUrl()
            .newBuilder()
            .addQueryParameter("zoom", view.zoom.coerceIn(0.0, 20.0).toString())
            .addQueryParameter("min", "${view.south},${view.east}")
            .addQueryParameter("max", "${view.north},${view.west}")
            .addQueryParameter("startTime", now.minusSeconds(seconds).toString())
            .addQueryParameter("endTime", now.plusSeconds(seconds).toString())
            .addQueryParameter("precision", "5").build()
        client.newCall(Request.Builder().url(url).header("User-Agent", BuildConfig.SCHEDULE_API_USER_AGENT).build())
            .execute().use { response ->
                check(response.isSuccessful) { "Map feed unavailable" }
                parse(JSONArray(response.body?.string() ?: "[]"))
            }
    }

    suspend fun enrich(train: TrainService): TrainService = withContext(Dispatchers.IO) {
        val url = (BuildConfig.SCHEDULE_API_BASE_URL.trimEnd('/') + "/api/v6/trip").toHttpUrl()
            .newBuilder().addQueryParameter("tripId", train.id).build()
        client.newCall(Request.Builder().url(url).header("User-Agent", BuildConfig.SCHEDULE_API_USER_AGENT).build())
            .execute().use { response ->
                check(response.isSuccessful)
                val root = org.json.JSONObject(response.body?.string() ?: "{}")
                val legs = root.optJSONArray("legs") ?: return@use train
                val leg = (0 until legs.length()).mapNotNull { legs.optJSONObject(it) }
                    .firstOrNull { it.optString("tripId") == train.id } ?: return@use train
                val stops = buildList {
                    GtfsAdapter.parsePlace(leg.optJSONObject("from"))?.let { add(it) }
                    leg.optJSONArray("intermediateStops")?.let { array ->
                        for (i in 0 until array.length()) GtfsAdapter.parsePlace(array.optJSONObject(i))?.let { add(it) }
                    }
                    GtfsAdapter.parsePlace(leg.optJSONObject("to"))?.let { add(it) }
                }
                val agency = leg.optString("agencyName")
                train.copy(stops = stops.takeIf { it.size >= 2 } ?: train.stops,
                    carrier = if (agency.isBlank()) train.carrier else GtfsAdapter.carrierFor(agency))
            }
    }

    data class RouteProfile(val path: List<MapPoint>, val sections: List<MapSegment>)

    suspend fun routeProfile(train: TrainService): RouteProfile? = withContext(Dispatchers.IO) {
        val id = train.id
        val url = (BuildConfig.SCHEDULE_API_BASE_URL.trimEnd('/') + "/api/v6/trip").toHttpUrl()
            .newBuilder().addQueryParameter("tripId", id).build()
        client.newCall(Request.Builder().url(url).header("User-Agent", BuildConfig.SCHEDULE_API_USER_AGENT).build())
            .execute().use { response ->
                check(response.isSuccessful)
                val legs = org.json.JSONObject(response.body?.string() ?: "{}").optJSONArray("legs")
                    ?: return@use null
                (0 until legs.length()).firstNotNullOfOrNull { index ->
                    val leg = legs.optJSONObject(index) ?: return@firstNotNullOfOrNull null
                    if (leg.optString("tripId") != id) return@firstNotNullOfOrNull null
                    val geometry = leg.optJSONObject("legGeometry") ?: return@firstNotNullOfOrNull null
                    val precision = geometry.optInt("precision", 6).coerceIn(0, 7)
                    val path = decode(geometry.optString("points"), precision)
                    if (path.size < 2) return@firstNotNullOfOrNull null
                    val calls = buildList {
                        leg.optJSONObject("from")?.let { add(it) }
                        leg.optJSONArray("intermediateStops")?.let { a ->
                            for (i in 0 until a.length()) a.optJSONObject(i)?.let { add(it) }
                        }
                        leg.optJSONObject("to")?.let { add(it) }
                    }
                    val points = calls.map { MapPoint(it.optDouble("lat"), it.optDouble("lon")) }
                    val cuts = routeCuts(path, points)
                    val sections = cuts.zipWithNext().mapIndexedNotNull { i, (start, end) ->
                        val dep = runCatching { Instant.parse(calls[i].optString("departure")) }.getOrNull()
                        val arr = runCatching { Instant.parse(calls[i+1].optString("arrival")) }.getOrNull()
                        if (dep == null || arr == null || arr <= dep) null
                        else MapSegment(train, path.subList(start, end+1), dep, arr)
                    }
                    RouteProfile(path, sections.takeIf { it.size == calls.size - 1 }.orEmpty())
                }
            }
    }

    // Keep station boundaries in travel order, including when a route doubles back.
    internal fun routeCuts(path: List<MapPoint>, stops: List<MapPoint>): List<Int> {
        if (stops.size < 2 || path.size < stops.size) return emptyList()
        val result = mutableListOf(0)
        for (i in 1 until stops.lastIndex) {
            val stop = stops[i]
            val scale = cos(Math.toRadians(stop.lat))
            var best = -1
            var error = 0.008 // Reject a poor match instead of reporting misleading distances.
            for (j in result.last()+1..path.size-stops.size+i) {
                val distance = hypot(stop.lat-path[j].lat, scale*(stop.lon-path[j].lon))
                if (distance < error) { best = j; error = distance }
                if (best >= 0 && distance > .012) break
            }
            if (best < 0) return emptyList()
            result += best
        }
        return result + path.lastIndex
    }

    private fun parse(array: JSONArray): List<MapSegment> {
        val result = mutableListOf<MapSegment>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val mode = obj.optString("mode")
            if (mode !in setOf("RAIL", "HIGHSPEED_RAIL", "LONG_DISTANCE", "REGIONAL_FAST_RAIL", "REGIONAL_RAIL",
                    "SUBURBAN", "NIGHT_RAIL", "OTHER") || mode == "OTHER") continue
            val from = obj.optJSONObject("from") ?: continue
            val to = obj.optJSONObject("to") ?: continue
            val dep = runCatching { Instant.parse(obj.optString("departure")) }.getOrNull() ?: continue
            val arr = runCatching { Instant.parse(obj.optString("arrival")) }.getOrNull() ?: continue
            val path = decode(obj.optString("polyline"))
            if (path.size < 2) continue
            fun station(p: org.json.JSONObject): Station {
                val name = p.optString("name")
                return Station(p.optString("stopId", name), name, name.substringBefore(' '),
                    latitude = p.optDouble("lat").takeIf { it.isFinite() },
                    longitude = p.optDouble("lon").takeIf { it.isFinite() })
            }
            val origin = station(from); val destination = station(to)
            val zone = RailwayClock.zone
            val scheduled = runCatching { Instant.parse(obj.optString("scheduledDeparture")) }.getOrDefault(dep)
            val delay = Duration.between(scheduled, dep).toMinutes().toInt().coerceAtLeast(0)
            val trips = obj.optJSONArray("trips") ?: continue
            for (j in 0 until trips.length()) {
                val trip = trips.optJSONObject(j) ?: continue
                val id = trip.optString("tripId").takeIf { it.isNotBlank() } ?: continue
                val label = trip.optString("displayName").ifBlank { trip.optString("routeShortName") }.ifBlank { "?" }
                val category = TrainCategory.entries.firstOrNull { label.startsWith(it.label, true) } ?: TrainCategory.REGIO
                val train = TrainService(id, label, null, category, Carrier("unknown", "—", "—"),
                    origin, destination, scheduled.atZone(zone).toLocalTime(), dep.atZone(zone).toLocalTime(), "",
                    delayMinutes = delay, status = if (delay > 0) ServiceStatus.DELAYED else ServiceStatus.ON_TIME,
                    stops = listOf(
                        Stop(origin, null, scheduled.atZone(zone).toLocalTime(), null, dep.atZone(zone).toLocalTime(), ""),
                        Stop(destination, arr.atZone(zone).toLocalTime(), null, arr.atZone(zone).toLocalTime(), null, "")
                    ), serviceDate = dep.atZone(zone).toLocalDate(), dataSource = DataSourceStatus.LIVE)
                result += MapSegment(train, path, dep, arr)
            }
        }
        return result
    }

    /** Google encoded polyline, precision 5. Reject truncated data. */
    internal fun decode(encoded: String, precision: Int = 5): List<MapPoint> {
        var index = 0
        fun component(): Int? {
            var value = 0
            var shift = 0
            while (index < encoded.length && shift <= 30) {
                val b = encoded[index++].code - 63
                if (b !in 0..63) return null
                value = value or ((b and 31) shl shift)
                if (b < 32) return if ((value and 1) != 0) (value shr 1).inv() else value shr 1
                shift += 5
            }
            return null
        }
        var lat = 0; var lon = 0
        val points = mutableListOf<MapPoint>()
        while (index < encoded.length) {
            val a = component() ?: return emptyList()
            val b = component() ?: return emptyList()
            lat += a; lon += b
            val scale = 10.0.pow(precision)
            val p = MapPoint(lat / scale, lon / scale)
            if (p.lat !in -90.0..90.0 || p.lon !in -180.0..180.0) return emptyList()
            points += p
        }
        return points
    }
}

