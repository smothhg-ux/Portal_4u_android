package com.portalpasazera.data

import android.content.Context
import com.portalpasazera.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class PlannerResult(val connections: List<RouteConnection>, val source: DataSourceStatus)

class RemotePlanner(context: Context) {
    private val base = BuildConfig.SCHEDULE_API_BASE_URL.trimEnd('/')
    private fun transport() = ScheduleHttpClient(RemoteScheduleRepository.defaultClient(),
        mapOf("User-Agent" to BuildConfig.SCHEDULE_API_USER_AGENT), File(contextDir, "planner_cache"))

    suspend fun stations(query: String): List<Station> = withContext(Dispatchers.IO) {
        if (base.isBlank() || query.trim().length < 2) return@withContext emptyList()
        val http = transport()
        try {
            http.reset()
            val url = "$base/api/v1/geocode".toHttpUrl().newBuilder()
                .addQueryParameter("text", query.trim()).addQueryParameter("type", "STOP").build()
            val array = JSONArray(http.get(url.toString()))
            val result = (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                if (o.optString("type") != "STOP" || o.optString("id").isBlank()) return@mapNotNull null
                val name = o.optString("name")
                Station(o.getString("id"), name, name,
                    latitude = o.optDouble("lat").takeIf { it.isFinite() },
                    longitude = o.optDouble("lon").takeIf { it.isFinite() })
            }.distinctBy { it.id }.take(8)
            http.commit()
            result
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { http.discard(); emptyList() }
    }

    suspend fun search(from: Station, to: Station, date: LocalDate, time: LocalTime): PlannerResult =
        withContext(Dispatchers.IO) {
            if (base.isBlank()) return@withContext PlannerResult(emptyList(), DataSourceStatus.NO_SOURCE)
            try {
                // Separate transport state for each search so concurrent station lookups cannot mix cache status.
                val client = transport()
                suspend fun stop(s: Station): String {
                    if (MockData.stations.none { it.id == s.id }) return s.id
                    val url = "$base/api/v1/geocode".toHttpUrl().newBuilder().addQueryParameter("text", s.name).build()
                    val array = JSONArray(client.get(url.toString()))
                    val matches = (0 until array.length()).mapNotNull { array.optJSONObject(it) }
                        .filter { it.optString("type") == "STOP" }
                    return (matches.firstOrNull { it.optString("name").equals(s.name, true) } ?: matches.firstOrNull())
                        ?.optString("id")?.takeIf { it.isNotBlank() } ?: error("Stop unavailable")
                }
                val url = "$base/api/v6/plan".toHttpUrl().newBuilder()
                    .addQueryParameter("fromPlace", stop(from)).addQueryParameter("toPlace", stop(to))
                    .addQueryParameter("time", date.atTime(time).atZone(RailwayClock.zone).toInstant().toString())
                    .addQueryParameter("transitModes", "RAIL").build()
                val root = JSONObject(client.get(url.toString()))
                val array = root.getJSONArray("itineraries")
                val source = if (client.usedCache) DataSourceStatus.CACHE else DataSourceStatus.LIVE
                val results = (0 until array.length()).mapNotNull { i ->
                    runCatching { parseConnection(array.getJSONObject(i), i, source) }.getOrNull()
                }
                client.commit()
                PlannerResult(results, source)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { PlannerResult(emptyList(), DataSourceStatus.OFFLINE) }
        }

    private val contextDir = context.filesDir
    private fun parseConnection(o: JSONObject, index: Int, source: DataSourceStatus): RouteConnection? {
        fun instant(s: String) = Instant.parse(s)
        fun local(s: String) = instant(s).atZone(RailwayClock.zone).toLocalTime()
        fun place(p: JSONObject): Station {
            val name = p.optString("name", "—")
            return Station(p.optString("stopId").ifBlank { name }, name, name)
        }
        fun platform(p: JSONObject) = p.optString("track").takeUnless { it == "null" }.orEmpty()
        val raw = o.getJSONArray("legs")
        val legs = mutableListOf<RouteLeg>()
        val starts = mutableListOf<Instant>()
        val ends = mutableListOf<Instant>()
        for (i in 0 until raw.length()) {
            val l = raw.getJSONObject(i)
            if (l.optString("mode") !in setOf("RAIL", "HIGHSPEED_RAIL", "LONG_DISTANCE", "NIGHT_RAIL",
                    "REGIONAL_RAIL", "REGIONAL_FAST_RAIL", "SUBURBAN", "SUBWAY")) continue
            val from = l.getJSONObject("from")
            val to = l.getJSONObject("to")
            val start = l.getString("startTime"); val end = l.getString("endTime")
            val scheduledStart = l.optString("scheduledStartTime").ifBlank { start }
            val scheduledEnd = l.optString("scheduledEndTime").ifBlank { end }
            val a = place(from); val b = place(to)
            val agency = l.optString("agencyName").ifBlank { "—" }
            val label = l.optString("displayName").ifBlank { l.optString("routeShortName") }.ifBlank { l.optString("tripShortName") }
            val parts = Regex("""^(\S+)\s+(\S+)(?:\s+(.+))?$""").matchEntire(label)
            val category = TrainCategory.entries.firstOrNull {
                parts?.groupValues?.get(1)?.equals(it.label, true) == true || label.equals(it.label, true)
            } ?: TrainCategory.REGIO
            val hasCategory = parts != null && parts.groupValues[1].equals(category.label, true)
            val number = if (hasCategory) parts!!.groupValues[2] else label.ifBlank { "—" }
            val name = if (hasCategory) parts!!.groupValues[3].ifBlank { null } else null
            val delay = Duration.between(instant(scheduledStart), instant(start)).toMinutes().toInt().coerceAtLeast(0)
            val train = TrainService(l.optString("tripId").ifBlank { "plan-$index-$i" },
                number, name, category,
                GtfsAdapter.carrierFor(agency), a, b, local(scheduledStart), local(start), platform(from),
                delayMinutes = delay, status = if (delay > 0) ServiceStatus.DELAYED else ServiceStatus.ON_TIME,
                serviceDate = instant(start).atZone(RailwayClock.zone).toLocalDate(),
                dataSource = source)
            legs += RouteLeg(train, a, b, local(scheduledStart), local(start), local(scheduledEnd), local(end),
                platform(from), platform(to))
            starts += instant(start); ends += instant(end)
        }
        if (legs.isEmpty()) return null
        val transfers = (0 until legs.lastIndex).map { Duration.between(ends[it], starts[it + 1]).toMinutes().toInt() }
        return RouteConnection(o.optString("id").ifBlank { "plan-$index" }, legs,
            local(o.getString("startTime")), local(o.getString("endTime")),
            (o.optInt("duration") / 60).coerceAtLeast(0), transfers)
    }
}
