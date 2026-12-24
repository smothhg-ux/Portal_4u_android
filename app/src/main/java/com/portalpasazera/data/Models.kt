package com.portalpasazera.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class TrainCategory(val label: String, val longLabel: String) {
    IC("IC", "InterCity"),
    EIC("EIC", "Express InterCity"),
    EIP("EIP", "Express InterCity Premium"),
    EC("EC", "EuroCity"),
    TLK("TLK", "Twoje Linie Kolejowe"),
    REGIO("REGIO", "Regional"),
    SKM("SKM", "Szybka Kolej Miejska"),
    KM("KM", "Koleje Mazowieckie")
}

enum class BoardType { DEPARTURES, ARRIVALS }

/** Where the currently displayed board data comes from. */
enum class DataSourceStatus { LIVE, CACHE, OFFLINE, NO_SOURCE }

enum class ServiceStatus {
    ON_TIME,
    DELAYED,
    CANCELLED,
    BOARDING,

    /** Archive states for services that already left / arrived. */
    DEPARTED,
    ARRIVED,
    DEPARTED_DELAYED,
    ARRIVED_DELAYED;

    val isArchive: Boolean
        get() = this == DEPARTED || this == ARRIVED || this == DEPARTED_DELAYED || this == ARRIVED_DELAYED
}

data class Station(
    val id: String,
    val name: String,
    val city: String,
    val platforms: Int = 8,
    val latitude: Double? = null,
    val longitude: Double? = null
) {
    val displayName: String get() = name
}

data class Carrier(
    val id: String,
    val name: String,
    val shortName: String
)

data class Stop(
    val station: Station,
    val scheduledArrival: LocalTime?,
    val scheduledDeparture: LocalTime?,
    val actualArrival: LocalTime?,
    val actualDeparture: LocalTime?,
    val platform: String,
    val track: String? = null,
    val platformChanged: Boolean = false,
    val distanceKm: Int = 0
)

data class TrainService(
    val id: String,
    val number: String,
    val name: String?,
    val category: TrainCategory,
    val carrier: Carrier,
    val origin: Station,
    val destination: Station,
    val scheduledTime: LocalTime,
    val actualTime: LocalTime,
    val platform: String,
    val platformChanged: Boolean = false,
    val delayMinutes: Int = 0,
    val delayReason: String? = null,
    val status: ServiceStatus = ServiceStatus.ON_TIME,
    val stops: List<Stop> = emptyList(),
    val currentStopIndex: Int = 0,
    val viaStations: List<String> = emptyList(),
    val boardType: BoardType = BoardType.DEPARTURES,
    /** Day the service runs; used to tell past / today / future stops apart. */
    val serviceDate: LocalDate? = null,
    /** Provenance of this service, shown as a badge in the UI. */
    val dataSource: DataSourceStatus = DataSourceStatus.NO_SOURCE
) {
    val title: String get() = "${category.label} $number"
    val subtitle: String get() = name?.let { "$it · ${carrier.shortName}" } ?: carrier.shortName
    val routeLabel: String get() = "${origin.city} → ${destination.city}"
}

data class RouteLeg(
    val train: TrainService,
    val from: Station,
    val to: Station,
    val departureScheduled: LocalTime,
    val departureActual: LocalTime,
    val arrivalScheduled: LocalTime,
    val arrivalActual: LocalTime,
    val departurePlatform: String,
    val arrivalPlatform: String,
    val platformChanged: Boolean = false
) {
    val durationMinutes: Int
        get() = java.time.Duration.between(departureScheduled, arrivalScheduled).toMinutes().toInt().coerceAtLeast(0)
}

data class RouteConnection(
    val id: String,
    val legs: List<RouteLeg>,
    val departureTime: LocalTime,
    val arrivalTime: LocalTime,
    val totalMinutes: Int,
    val transferMinutes: List<Int> = emptyList(),
    val priceFromPln: Int? = null
) {
    val transfers: Int get() = (legs.size - 1).coerceAtLeast(0)
    val isDirect: Boolean get() = legs.size == 1
}

data class FavoriteRoute(
    val id: String,
    val origin: Station,
    val destination: Station
) {
    val label: String get() = "${origin.city} → ${destination.city}"
}

data class StationBoardEntry(
    val train: TrainService,
    val time: LocalTime,
    val actualTime: LocalTime,
    val destinationLabel: String,
    val platform: String,
    val platformChanged: Boolean,
    val delayMinutes: Int,
    val status: ServiceStatus,
    val via: List<String>
)

data class LiveAlert(
    val id: String,
    val type: AlertType,
    val trainLabel: String,
    val platformFrom: String? = null,
    val platformTo: String? = null,
    val delayMinutes: Int = 0,
    val createdAt: LocalDateTime = RailwayClock.nowDateTime()
)

enum class AlertType { PLATFORM_CHANGE, DELAY, CANCELLATION, INFO }

data class JourneyQuery(
    val origin: Station?,
    val destination: Station?,
    val date: LocalDate = RailwayClock.today(),
    val time: LocalTime = RailwayClock.now()
)

