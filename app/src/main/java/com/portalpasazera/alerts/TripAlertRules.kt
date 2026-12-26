package com.portalpasazera.alerts

enum class TripEventKind { DELAY, PLATFORM, DEPARTURE, CANCELLED }
data class TripEvent(val kind: TripEventKind, val key: String)

object TripAlertRules {
    fun events(previousDelay: Int, delay: Int, previousPlatform: String, platform: String,
        minutesToDeparture: Long?, cancelled: Boolean = false): List<TripEvent> = buildList {
        if (cancelled) {
            add(TripEvent(TripEventKind.CANCELLED, "cancelled"))
            return@buildList
        }
        if (delay - previousDelay >= 5) add(TripEvent(TripEventKind.DELAY, "delay:$delay"))
        if (platform.isNotBlank() && previousPlatform.isNotBlank() && platform != previousPlatform) {
            add(TripEvent(TripEventKind.PLATFORM, "platform:$platform"))
        }
        if (minutesToDeparture != null && minutesToDeparture in 0..15) {
            add(TripEvent(TripEventKind.DEPARTURE, "departure"))
        }
    }
}
