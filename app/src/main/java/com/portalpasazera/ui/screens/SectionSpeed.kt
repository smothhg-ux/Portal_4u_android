package com.portalpasazera.ui.screens

import com.portalpasazera.data.MapPoint
import com.portalpasazera.data.StopState
import java.time.Duration
import java.time.Instant
import kotlin.math.*

internal fun timelineStates(legs: List<Pair<Instant, Instant>>, now: Instant): List<StopState> {
    if (legs.isEmpty()) return emptyList()
    val cursor = legs.indexOfFirst { now < it.first }.let { if (it < 0) legs.size else it }
    return List(legs.size + 1) { i ->
        when {
            i < cursor -> StopState.PASSED
            i > cursor -> StopState.PLANNED
            i == 0 || now < legs[i - 1].second -> StopState.NEXT
            i == legs.size -> StopState.PASSED
            else -> StopState.CURRENT
        }
    }
}

/** Average over the same track geometry and interval as the estimated map position. */
internal fun sectionSpeedKmh(path: List<MapPoint>, start: Instant, end: Instant): Int? {
    if (path.size < 2 || end <= start) return null
    val seconds = Duration.between(start, end).seconds
    if (seconds <= 0) return null
    var km = 0.0
    for (i in 1 until path.size) {
        val a = path[i - 1]
        val b = path[i]
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin((lat2 - lat1) / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        km += 12742.0 * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
    val speed = km * 3600 / seconds
    return speed.takeIf { it in 0.5..600.0 }?.roundToInt()
}
