package com.portalpasazera.ui

import com.portalpasazera.data.*
import kotlin.math.abs

/** Keep equal names in different towns separate, but collapse nearby platform duplicates. */
internal fun stationSuggestions(query: String, candidates: List<Station>): List<Station> {
    if (query.isBlank()) return emptyList()
    val result = mutableListOf<Station>()
    val spaces = Regex("\\s+")
    fun normalized(text: String) = text.trim().replace(spaces, " ").lowercase()
    for (station in candidates) {
        if (station.name.isBlank() || station.id.isBlank()) continue
        if (result.any { old ->
                old.id == station.id || (normalized(old.name) == normalized(station.name) &&
                    normalized(old.city) == normalized(station.city) &&
                    old.latitude != null && old.longitude != null &&
                    station.latitude != null && station.longitude != null &&
                    abs(old.latitude - station.latitude) < .002 &&
                    abs(old.longitude - station.longitude) < .002)
            }) continue
        result += station
    }
    val needle = normalized(query)
    return result.sortedBy {
        val name = normalized(it.name)
        when {
            name == needle -> 0
            name.startsWith(needle) -> 1
            else -> 2
        }
    }
}

internal fun departureKeys(entries: List<StationBoardEntry>): List<String> {
    val occurrences = mutableMapOf<String, Int>()
    return entries.map {
        val key = "${it.train.id}|${it.train.serviceDate}|${it.time}"
        val repeat = occurrences.getOrDefault(key, 0)
        occurrences[key] = repeat + 1
        "$key|$repeat"
    }
}

/** Build choices before applying user-selected categories and company limits. */
internal fun categoryChoices(entries: List<StationBoardEntry>, selected: Set<TrainCategory>): List<TrainCategory> {
    val byCategory = entries.groupBy { it.train.category }
    val byCarrier = entries.groupingBy { it.train.carrier.id }.eachCount()
    return TrainCategory.entries.filter { category ->
        if (category in selected) return@filter true
        val matching = byCategory[category] ?: return@filter false
        if (matching.size == entries.size) return@filter false
        val id = matching.first().train.carrier.id
        // A category with exactly the same services as a carrier would repeat that chip.
        matching.size != byCarrier[id] || matching.any { it.train.carrier.id != id }
    }
}
