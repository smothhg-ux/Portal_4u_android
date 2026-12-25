package com.portalpasazera.ui

// Store only the latest successful observation per UTC hour. Never reuse yesterday's values.
internal fun radarSlot(hour: Long) = "radar" + (hour % 24)

internal fun radarHistory(hour: Long, read: (String) -> String?): List<Int?> =
    (hour - 23..hour).map { h ->
        read(radarSlot(h))?.takeIf { it.startsWith("$h:") }
            ?.substringAfter(':')?.toIntOrNull()?.takeIf { it >= 0 }
    }
