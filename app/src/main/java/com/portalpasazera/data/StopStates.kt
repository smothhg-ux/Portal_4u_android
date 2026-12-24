package com.portalpasazera.data

import java.time.LocalDate
import java.time.LocalTime

/** Display state of a single stop in the stop map. */
enum class StopState { PASSED, CURRENT, NEXT, PLANNED }

/**
 * Resolves the display state of every stop:
 * - past trains: everything passed;
 * - future trains: everything planned;
 * - cancelled trains: everything planned;
 * - today: passed / current / next / planned around the live position.
 */
fun computeStopStates(
    stops: List<Stop>,
    status: ServiceStatus,
    serviceDate: LocalDate?,
    today: LocalDate = RailwayClock.today(),
    now: LocalTime = RailwayClock.now()
): List<StopState> {
    if (stops.isEmpty()) return emptyList()
    if (status == ServiceStatus.CANCELLED) return List(stops.size) { StopState.PLANNED }

    if (serviceDate != null && serviceDate.isBefore(today)) return List(stops.size) { StopState.PASSED }
    if (serviceDate != null && serviceDate.isAfter(today)) return List(stops.size) { StopState.PLANNED }
    if (status.isArchive) return List(stops.size) { StopState.PASSED }

    // A stop is only "passed" once the train has left it (departure), so a
    // train dwelling at a platform is shown as the current stop.
    val references = stops.map {
        it.actualDeparture ?: it.actualArrival ?: it.scheduledDeparture ?: it.scheduledArrival
    }
    val firstUpcoming = references.indexOfFirst { it != null && !it.isBefore(now) }
    return stops.mapIndexed { index, stop ->
        when {
            firstUpcoming == -1 || index < firstUpcoming -> StopState.PASSED
            index == firstUpcoming -> {
                val arrival = stop.actualArrival ?: stop.scheduledArrival
                val departure = stop.actualDeparture ?: stop.scheduledDeparture
                val atStation = arrival != null && !arrival.isAfter(now) &&
                    (departure == null || now.isBefore(departure))
                if (atStation) StopState.CURRENT else StopState.NEXT
            }
            else -> StopState.PLANNED
        }
    }
}
