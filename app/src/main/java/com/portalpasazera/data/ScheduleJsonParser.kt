package com.portalpasazera.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime

/**
 * Parser for the schedule JSON contract (see docs/SCHEDULE_API.md).
 *
 * Pure Kotlin + org.json so it can be unit-tested on the JVM and reused by
 * any proxy / GTFS converter that produces the documented shape.
 */
object ScheduleJsonParser {

    fun parseBoard(json: String, type: BoardType): List<StationBoardEntry> {
        val root = JSONObject(json)
        val services = root.optJSONArray("services") ?: return emptyList()
        val entries = mutableListOf<StationBoardEntry>()
        for (index in 0 until services.length()) {
            val service = services.optJSONObject(index) ?: continue
            val entry = runCatching { parseService(service, type) }.getOrNull() ?: continue
            entries += entry
        }
        return entries
            .distinctBy { it.train.id }
            .sortedBy { it.time }
    }

    fun parseService(json: String, type: BoardType): StationBoardEntry? =
        runCatching { parseService(JSONObject(json), type) }.getOrNull()

    private fun parseService(o: JSONObject, type: BoardType): StationBoardEntry? {
        val number = o.optString("number").trim().ifBlank { return null }
        val scheduled = parseTime(o.optString("scheduledTime")) ?: return null
        val actual = parseTime(o.optString("actualTime")) ?: scheduled
        val platform = o.optString("platform").trim()
        val platformChanged = o.optBoolean("platformChanged", false)
        val delay = o.optInt("delayMinutes", 0).coerceAtLeast(0)
        val status = parseStatus(o.optString("status"))
        val delayReason = parseDelayReason(o)
        val category = parseCategory(o.optString("category"))
        val carrier = parseCarrier(o.optJSONObject("carrier"))
        val origin = parseStation(o.optJSONObject("origin"))
            ?: Station("unknown", "Unknown", "Unknown")
        val destination = parseStation(o.optJSONObject("destination")) ?: origin
        val name = o.optString("name").trim().ifBlank { null }
        val via = o.optJSONArray("via")?.let { array ->
            (0 until array.length()).mapNotNull { i -> array.optString(i).takeIf { it.isNotBlank() } }
        } ?: emptyList()
        val stops = parseStops(o, origin, destination, actual, platform, type)
        val id = o.optString("id").trim().ifBlank { "$number-$scheduled" }

        val train = TrainService(
            id = id,
            number = number,
            name = name,
            category = category,
            carrier = carrier,
            origin = origin,
            destination = destination,
            scheduledTime = scheduled,
            actualTime = actual,
            platform = platform,
            platformChanged = platformChanged,
            delayMinutes = delay,
            delayReason = delayReason,
            status = status,
            stops = stops,
            viaStations = via,
            boardType = type
        )

        return StationBoardEntry(
            train = train,
            time = scheduled,
            actualTime = actual,
            destinationLabel = if (type == BoardType.DEPARTURES) destination.name else origin.name,
            platform = platform,
            platformChanged = platformChanged,
            delayMinutes = delay,
            status = status,
            via = via
        )
    }

    private fun parseStops(
        o: JSONObject,
        origin: Station,
        destination: Station,
        actualTime: LocalTime,
        platform: String,
        type: BoardType
    ): List<Stop> {
        val parsed = o.optJSONArray("stops")?.let { parseStopArray(it) } ?: emptyList()
        if (parsed.isNotEmpty()) return parsed
        // Keep the stop map usable even if the source omits the stop list.
        // The platform only belongs to the stop the data is actually for.
        return if (type == BoardType.DEPARTURES) {
            listOf(
                Stop(origin, null, actualTime, null, actualTime, platform),
                Stop(destination, actualTime, null, actualTime, null, "")
            )
        } else {
            listOf(
                Stop(origin, null, actualTime, null, actualTime, ""),
                Stop(destination, actualTime, null, actualTime, null, platform)
            )
        }
    }

    private fun parseStopArray(array: JSONArray): List<Stop> {
        val stops = mutableListOf<Stop>()
        for (index in 0 until array.length()) {
            val stopObject = array.optJSONObject(index) ?: continue
            val station = parseStation(stopObject.optJSONObject("station")) ?: continue
            stops += Stop(
                station = station,
                scheduledArrival = parseTime(stopObject.optString("scheduledArrival")),
                scheduledDeparture = parseTime(stopObject.optString("scheduledDeparture")),
                actualArrival = parseTime(stopObject.optString("actualArrival")),
                actualDeparture = parseTime(stopObject.optString("actualDeparture")),
                platform = stopObject.optString("platform").trim(),
                track = stopObject.optString("track").trim().ifBlank { null },
                platformChanged = stopObject.optBoolean("platformChanged", false),
                distanceKm = stopObject.optInt("distanceKm", 0)
            )
        }
        return stops
    }

    /** Stops of a single service object (details endpoint). */
    fun parseServiceStops(json: String): List<Stop> {
        val root = JSONObject(json)
        val service = root.optJSONObject("service") ?: root
        val array = service.optJSONArray("stops") ?: return emptyList()
        return parseStopArray(array)
    }

    /**
     * Reads the delay cause when the source really provides one:
     * delayReason / cause / description fields or the first alert text.
     */
    private fun parseDelayReason(o: JSONObject): String? {
        sequenceOf("delayReason", "cause", "description")
            .map { o.optString(it).trim() }
            .firstOrNull { it.isNotBlank() }
            ?.let { return it }
        val alerts = o.optJSONArray("alerts") ?: return null
        for (index in 0 until alerts.length()) {
            val alert = alerts.optJSONObject(index) ?: continue
            sequenceOf("description", "descriptionText", "headerText", "header", "cause")
                .map { alert.optString(it).trim() }
                .firstOrNull { it.isNotBlank() }
                ?.let { return it }
        }
        return null
    }

    private fun parseStation(o: JSONObject?): Station? {
        if (o == null) return null
        val name = o.optString("name").trim().ifBlank { return null }
        val id = o.optString("id").trim().ifBlank { name.lowercase().replace(' ', '-') }
        val city = o.optString("city").trim().ifBlank { name.substringBeforeLast(' ', name) }
        val platforms = o.optInt("platforms", 8).coerceAtLeast(1)
        return Station(id = id, name = name, city = city, platforms = platforms)
    }

    private fun parseCarrier(o: JSONObject?): Carrier {
        if (o == null) return Carrier("unknown", "Unknown operator", "?")
        val name = o.optString("name").trim().ifBlank { o.optString("shortName", "Operator") }
        val shortName = o.optString("shortName").trim().ifBlank { name.take(4).uppercase() }
        val id = o.optString("id").trim().ifBlank { shortName.lowercase() }
        return Carrier(id = id, name = name, shortName = shortName)
    }

    private fun parseCategory(raw: String): TrainCategory {
        val value = raw.trim().uppercase()
        return TrainCategory.entries.firstOrNull { it.label.equals(value, true) || it.name == value }
            ?: TrainCategory.REGIO
    }

    private fun parseStatus(raw: String): ServiceStatus {
        val value = raw.trim().uppercase()
        return ServiceStatus.entries.firstOrNull { it.name == value } ?: ServiceStatus.ON_TIME
    }

    /** Accepts "HH:mm", "HH:mm:ss" and ISO date-times ("2026-12-18T10:20:00Z"). */
    fun parseTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val text = raw.trim()
        val timePart = when {
            'T' in text -> text.substringAfter('T')
            ' ' in text -> text.substringAfter(' ')
            else -> text
        }
        val normalized = timePart.take(5)
        return runCatching { LocalTime.parse(normalized) }.getOrNull()
    }
}
