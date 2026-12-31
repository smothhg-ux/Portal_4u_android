package com.portalpasazera.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Adapter for GTFS-based transit APIs in the MOTIS shape - for example the
 * free Transitous instance (https://api.transitous.org), which needs no key
 * and no own server:
 *
 * GET {base}/api/v1/geocode?text={stationName}
 * GET {base}/api/v1/stoptimes?stopId={stopId}&n=40&time={ISO instant}
 *
 * Both calls go through the cached [ScheduleHttpClient], so the board falls
 * back to the last successful response when the network is down.
 */
object GtfsAdapter : ScheduleAdapter {

    override val id: String = ScheduleAdapters.GTFS

    private const val PAGE_SIZE = 40

    override suspend fun fetch(
        http: ScheduleHttpClient,
        request: ScheduleRequest
    ): List<StationBoardEntry> {
        val base = request.baseUrl.trimEnd('/')
        val stopId = resolveStopId(http, base, request.station.name)
        val day = request.fullDay && request.type == BoardType.DEPARTURES
        val now = Instant.now()
        val start = boardStart(request.date, day, now)
        val count = if (day) 300 else PAGE_SIZE
        val entries = mutableListOf<StationBoardEntry>()
        val seen = mutableSetOf<String>()
        var cursor: String? = null
        do {
            val url = "$base/api/v1/stoptimes".toHttpUrl().newBuilder()
                .addQueryParameter("stopId", stopId)
                .addQueryParameter("n", count.toString())
                .addQueryParameter("arriveBy", (request.type == BoardType.ARRIVALS).toString())
                .apply {
                    if (cursor == null) addQueryParameter("time", start.toString())
                    else addQueryParameter("pageCursor", cursor)
                }.build()
            val root = JSONObject(http.get(url.toString()))
            entries += parseStoptimes(root, request, http.diagnostics)
            if (!day) break
            val rows = root.optJSONArray("stopTimes") ?: break
            val last = rows.optJSONObject(rows.length()-1)?.optJSONObject("place") ?: break
            val lastDate = parseDateTime(last.optString("departure"))?.toLocalDate()
            if (lastDate != null && lastDate > request.date) break
            cursor = root.optString("nextPageCursor").takeIf { it.isNotBlank() && it != "null" }
        } while (cursor != null && seen.add(cursor) && seen.size < 12)
        http.diagnostics?.note("stoptimes.services", entries.size.toString())
        return entries.distinctBy { it.train.id }.sortedBy { it.time }
    }

    internal fun boardStart(date: LocalDate, fullDay: Boolean, now: Instant): Instant {
        val zone = RailwayClock.zone
        return if (!fullDay && date == now.atZone(zone).toLocalDate())
            now.truncatedTo(ChronoUnit.SECONDS)
        else date.atStartOfDay(zone).toInstant()
    }

    private suspend fun resolveStopId(http: ScheduleHttpClient, base: String, name: String): String {
        val url = "$base/api/v1/geocode".toHttpUrl()
            .newBuilder()
            .addQueryParameter("text", name)
            .build()
            .toString()
        val array = JSONArray(http.get(url))
        var best: JSONObject? = null
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (item.optString("type") != "STOP") continue
            if (best == null) best = item
            if (item.optString("name").equals(name, ignoreCase = true)) {
                best = item
                break
            }
        }
        val chosen = best ?: throw IOException("No stop found for $name")
        http.diagnostics?.note("stopId", chosen.optString("id"))
        http.diagnostics?.note("stop.label", chosen.optString("name"))
        http.diagnostics?.note("stop.timezone", chosen.optString("tz"))
        return chosen.optString("id").takeIf { it.isNotBlank() }
            ?: throw IOException("No stop found for $name")
    }

    private fun parseStoptimes(
        root: JSONObject,
        request: ScheduleRequest,
        diagnostics: ScheduleDiagnostics? = null
    ): List<StationBoardEntry> {
        val array = root.optJSONArray("stopTimes") ?: run {
            diagnostics?.note("stoptimes.rawCount", "0 (missing stopTimes)")
            return emptyList()
        }
        val entries = mutableListOf<StationBoardEntry>()
        var noTime = 0
        var wrongDate = 0
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val place = item.optJSONObject("place") ?: continue
            when (val outcome = parseStoptime(item, place, request)) {
                is StoptimeOutcome.Parsed -> entries += outcome.entry
                StoptimeOutcome.NoTime -> noTime++
                StoptimeOutcome.WrongDate -> wrongDate++
            }
        }
        diagnostics?.apply {
            note("stoptimes.rawCount", array.length().toString())
            note("stoptimes.droppedNoTime", noTime.toString())
            note("stoptimes.droppedWrongDate", wrongDate.toString())
        }
        return entries.distinctBy { it.train.id }.sortedBy { it.time }
    }

    private sealed interface StoptimeOutcome {
        data class Parsed(val entry: StationBoardEntry) : StoptimeOutcome
        data object NoTime : StoptimeOutcome
        data object WrongDate : StoptimeOutcome
    }

    private fun parseStoptime(
        item: JSONObject,
        place: JSONObject,
        request: ScheduleRequest
    ): StoptimeOutcome {
        val isDeparture = request.type == BoardType.DEPARTURES
        val actualDateTime = parseDateTime(place.optString(if (isDeparture) "departure" else "arrival"))
            ?: return StoptimeOutcome.NoTime
        // Late-night requests may return services of the next day; they belong
        // to the next day's board and must not be mislabelled as past today.
        if (actualDateTime.toLocalDate() != request.date) return StoptimeOutcome.WrongDate
        val actual = actualDateTime.toLocalTime()
        val scheduled = parseTime(place.optString(if (isDeparture) "scheduledDeparture" else "scheduledArrival")) ?: actual
        var difference = Duration.between(scheduled, actual).toMinutes().toInt()
        if (difference < -12 * 60) difference += 24 * 60 // overnight service
        val delay = difference.coerceAtLeast(0)
        val cancelled = place.optBoolean("cancelled", false)
        val delayReason = delayReasonFrom(place)
        val trackRaw = place.optString("track").trim()
        val scheduledTrack = place.optString("scheduledTrack").trim()
        val (platform, track) = splitPlatformTrack(trackRaw)
        val headsign = item.optString("headsign").trim()
        val agency = item.optString("agencyName").trim()
        val routeShort = item.optString("routeShortName").trim()
        val category = categoryFor(routeShort, agency, item.optString("mode"))
        val carrier = carrierFor(agency)
        val number = numberFor(routeShort, category)
        val status = when {
            cancelled -> ServiceStatus.CANCELLED
            isDeparture && actualDateTime.toInstant() < Instant.now() ->
                if (delay > 0) ServiceStatus.DEPARTED_DELAYED else ServiceStatus.DEPARTED
            delay > 0 -> ServiceStatus.DELAYED
            else -> ServiceStatus.ON_TIME
        }
        val directionStation = Station(
            id = "dir-" + headsign.lowercase().replace(' ', '-').ifBlank { "unknown" },
            name = headsign.ifBlank { place.optString("name").ifBlank { request.station.name } },
            city = headsign.substringBefore(' ').ifBlank { request.station.city }
        )
        val boardStation = request.station.copy(
            latitude = place.optDouble("lat").takeIf { it.isFinite() && it in -90.0..90.0 },
            longitude = place.optDouble("lon").takeIf { it.isFinite() && it in -180.0..180.0 }
        )
        val origin = if (isDeparture) boardStation else directionStation
        val destination = if (isDeparture) directionStation else boardStation
        val tripId = item.optString("tripId").ifBlank { "$number-$scheduled-$track" }
        val changed = trackRaw.isNotBlank() && scheduledTrack.isNotBlank() && trackRaw != scheduledTrack

        // MOTIS stoptimes do not include the full trip; keep a two-stop summary.
        val stops = listOf(
            Stop(
                station = origin,
                scheduledArrival = if (isDeparture) null else scheduled,
                scheduledDeparture = if (isDeparture) scheduled else null,
                actualArrival = if (isDeparture) null else actual,
                actualDeparture = if (isDeparture) actual else null,
                platform = if (isDeparture) platform else "",
                track = if (isDeparture) track else null
            ),
            Stop(
                station = destination,
                scheduledArrival = if (isDeparture) null else scheduled,
                scheduledDeparture = if (isDeparture) scheduled else null,
                actualArrival = if (isDeparture) null else actual,
                actualDeparture = if (isDeparture) actual else null,
                platform = if (isDeparture) "" else platform,
                track = if (isDeparture) null else track
            )
        )

        val train = TrainService(
            id = tripId,
            number = number,
            name = null,
            category = category,
            carrier = carrier,
            origin = origin,
            destination = destination,
            scheduledTime = scheduled,
            actualTime = actual,
            platform = platform,
            platformChanged = changed,
            delayMinutes = delay,
            delayReason = delayReason,
            status = status,
            stops = stops,
            boardType = request.type
        )

        return StoptimeOutcome.Parsed(
            StationBoardEntry(
                train = train,
                time = scheduled,
                actualTime = actual,
                destinationLabel = if (isDeparture) destination.name else origin.name,
                platform = platform,
                platformChanged = changed,
                delayMinutes = delay,
                status = status,
                via = emptyList()
            )
        )
    }

    override suspend fun fetchStops(
        http: ScheduleHttpClient,
        baseUrl: String,
        train: TrainService
    ): List<Stop>? {
        val url = "${baseUrl.trimEnd('/')}/api/v1/trip".toHttpUrl()
            .newBuilder()
            .addQueryParameter("tripId", train.id)
            .build()
            .toString()
        val root = JSONObject(http.get(url))
        val legs = root.optJSONArray("legs") ?: return null
        val legObjects = (0 until legs.length()).mapNotNull { legs.optJSONObject(it) }
        val leg = legObjects.firstOrNull { it.optString("tripId") == train.id }
            ?: legObjects.firstOrNull()
            ?: return null
        val stops = mutableListOf<Stop>()
        parsePlace(leg.optJSONObject("from"))?.let { stops += it }
        leg.optJSONArray("intermediateStops")?.let { array ->
            for (index in 0 until array.length()) {
                parsePlace(array.optJSONObject(index))?.let { stops += it }
            }
        }
        parsePlace(leg.optJSONObject("to"))?.let { stops += it }
        return stops.takeIf { it.size >= 2 }
    }

    internal fun parsePlace(o: JSONObject?): Stop? {
        if (o == null) return null
        val name = o.optString("name").trim().ifBlank { return null }
        val id = o.optString("stopId").trim().ifBlank { name.lowercase().replace(' ', '-') }
        val trackRaw = o.optString("track").trim()
        val scheduledTrack = o.optString("scheduledTrack").trim()
        val (platform, track) = splitPlatformTrack(trackRaw)
        return Stop(
            station = Station(id, name, name.substringBefore(' '),
                latitude = o.optDouble("lat").takeIf { it.isFinite() && it in -90.0..90.0 },
                longitude = o.optDouble("lon").takeIf { it.isFinite() && it in -180.0..180.0 }),
            scheduledArrival = parseTime(o.optString("scheduledArrival")),
            scheduledDeparture = parseTime(o.optString("scheduledDeparture")),
            actualArrival = parseTime(o.optString("arrival")),
            actualDeparture = parseTime(o.optString("departure")),
            platform = platform,
            track = track,
            platformChanged = trackRaw.isNotBlank() && scheduledTrack.isNotBlank() && trackRaw != scheduledTrack
        )
    }

    /** MOTIS packs platform and track into one string: "2 t. 1", "t. 2", "4". */
    private fun splitPlatformTrack(raw: String): Pair<String, String?> {
        val text = raw.trim()
        if (text.isEmpty()) return "" to null
        val marker = Regex("""\bt\.\s*(.+)$""").find(text)
        if (marker != null) {
            val platform = text.substring(0, marker.range.first).trim().trimEnd('.', ' ')
            val track = marker.groupValues[1].trim()
            return platform to track.ifBlank { null }
        }
        return text to null
    }

    /** MOTIS exposes the cause in the stop's alerts, when the feed has it. */
    private fun delayReasonFrom(place: JSONObject): String? {
        val alerts = place.optJSONArray("alerts") ?: return null
        for (index in 0 until alerts.length()) {
            val alert = alerts.optJSONObject(index) ?: continue
            sequenceOf("descriptionText", "headerText", "cause")
                .map { alert.optString(it).trim() }
                .firstOrNull { it.isNotBlank() && it != "UNKNOWN_CAUSE" }
                ?.let { return it }
        }
        return null
    }

    private fun categoryFor(routeShort: String, agency: String, mode: String): TrainCategory {
        val token = routeShort.trim().uppercase().split(' ').firstOrNull()?.substringBefore('/') ?: ""
        return when {
            agency.contains("SKM", ignoreCase = true) -> TrainCategory.SKM
            agency.contains("Koleje Mazowieckie", ignoreCase = true) -> TrainCategory.KM
            token.startsWith("EIP") -> TrainCategory.EIP
            token.startsWith("EIC") -> TrainCategory.EIC
            token.startsWith("TLK") -> TrainCategory.TLK
            token.startsWith("EC") -> TrainCategory.EC
            token.startsWith("IC") -> TrainCategory.IC
            token.startsWith("KM") -> TrainCategory.KM
            token.startsWith("S") && token.length <= 3 -> TrainCategory.SKM
            mode.uppercase() == "SUBURBAN" -> TrainCategory.SKM
            else -> TrainCategory.REGIO
        }
    }

    internal fun carrierFor(agency: String): Carrier = when {
        agency.contains("PKP Intercity", ignoreCase = true) -> Carrier("pkp", "PKP Intercity", "PKP IC")
        agency.contains("SKM", ignoreCase = true) -> Carrier("skm", "SKM", "SKM")
        agency.contains("Koleje Mazowieckie", ignoreCase = true) -> Carrier("km", "Koleje Mazowieckie", "KM")
        agency.contains("POLREGIO", ignoreCase = true) ||
            agency.contains("Przewozy Regionalne", ignoreCase = true) -> Carrier("pr", "POLREGIO", "POLREGIO")
        agency.contains("WKD", ignoreCase = true) ||
            agency.contains("Warszawska Kolej", ignoreCase = true) -> Carrier("wkd", "Warszawska Kolej Dojazdowa", "WKD")
        agency.isBlank() -> Carrier("unknown", "Unknown operator", "?")
        else -> Carrier(agency.lowercase().replace(' ', '-'), agency, agency.take(6).uppercase())
    }

    private fun numberFor(routeShort: String, category: TrainCategory): String {
        val trimmed = routeShort.trim()
        if (trimmed.isBlank()) return "?"
        return trimmed.removePrefix(category.label).trim().ifBlank { trimmed }
    }

    private fun parseDateTime(raw: String): ZonedDateTime? {
        if (raw.isBlank()) return null
        return runCatching { Instant.parse(raw).atZone(RailwayClock.zone) }
            .getOrNull()
            ?: runCatching { LocalDateTime.parse(raw).atZone(RailwayClock.zone) }.getOrNull()
    }

    private fun parseTime(raw: String): LocalTime? = parseDateTime(raw)?.toLocalTime()
}



