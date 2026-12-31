package com.portalpasazera.ui

internal fun fillRadarGaps(hour: Long, local: List<Int?>, samples: List<Pair<Long, Int>>): List<Int?> {
    val latest = samples.filter { it.second >= 0 }.sortedBy { it.first }.associate { it.first / 3600 to it.second }
    return local.mapIndexed { i, value -> value ?: latest[hour - local.lastIndex + i] }
}

// Store only the latest successful observation per UTC hour. Never reuse yesterday's values.
internal fun radarSlot(hour: Long) = "radar" + (hour % 24)

internal fun radarHistory(hour: Long, read: (String) -> String?): List<Int?> =
    (hour - 23..hour).map { h ->
        read(radarSlot(h))?.takeIf { it.startsWith("$h:") }
            ?.substringAfter(':')?.toIntOrNull()?.takeIf { it >= 0 }
    }
