package com.portalpasazera.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.random.Random

class TrainRepository {

    private val _favoriteStationIds = MutableStateFlow(setOf("waw-c", "krk"))
    val favoriteStationIds: StateFlow<Set<String>> = _favoriteStationIds.asStateFlow()

    private val _homeStationId = MutableStateFlow("waw-c")
    val homeStationId: StateFlow<String> = _homeStationId.asStateFlow()

    private val _favoriteRoutes = MutableStateFlow(
        listOf(
            FavoriteRoute("fr1", MockData.stationById("waw-c"), MockData.stationById("krk")),
            FavoriteRoute("fr2", MockData.stationById("waw-c"), MockData.stationById("gd-g"))
        )
    )
    val favoriteRoutes: StateFlow<List<FavoriteRoute>> = _favoriteRoutes.asStateFlow()

    private val _alerts = MutableStateFlow(MockData.liveAlerts())
    val alerts: StateFlow<List<LiveAlert>> = _alerts.asStateFlow()

    private val _lastUpdated = MutableStateFlow(RailwayClock.nowDateTime())
    val lastUpdated: StateFlow<LocalDateTime> = _lastUpdated.asStateFlow()

    // Cache key -> board entries; simulates offline cache
    private val boardCache = mutableMapOf<String, List<StationBoardEntry>>()
    private val knownTrains = mutableMapOf<String, TrainService>()

    fun getStations(): List<Station> = MockData.stations

    fun searchStations(query: String): List<Station> {
        if (query.isBlank()) return MockData.stations.take(6)
        val q = query.trim().lowercase()
        return MockData.stations.filter {
            it.name.lowercase().contains(q) || it.city.lowercase().contains(q)
        }.take(8)
    }

    fun getStation(id: String): Station = MockData.stationById(id)

    fun getBoard(stationId: String, type: BoardType, date: LocalDate): List<StationBoardEntry> {
        val key = cacheKey(stationId, type, date)
        val cached = boardCache[key]
        if (cached != null) return cached
        val station = MockData.stationById(stationId)
        val fresh = MockData.boardFor(station, type, date)
        fresh.forEach { knownTrains[it.train.id] = it.train }
        if (boardCache.size > 24) boardCache.clear()
        boardCache[key] = fresh
        return fresh
    }

    private fun cacheKey(stationId: String, type: BoardType, date: LocalDate): String =
        "$stationId:${type.name}:$date"

    fun getConnections(origin: Station, destination: Station, date: LocalDate, time: LocalTime): List<RouteConnection> {
        val connections = MockData.buildConnections(origin, destination, date, time)
        connections.flatMap { it.legs }.forEach { knownTrains[it.train.id] = it.train }
        return connections
    }

    fun rememberTrain(train: TrainService) {
        knownTrains[train.id] = train
    }

    fun getTrainById(trainId: String): TrainService? {
        knownTrains[trainId]?.let { return it }
        // Search in all cached boards
        boardCache.values.flatten().forEach { if (it.train.id == trainId) return it.train }
        return null
    }

    fun toggleFavoriteStation(stationId: String) {
        _favoriteStationIds.update { current ->
            if (stationId in current) current - stationId else current + stationId
        }
    }

    fun setHomeStation(stationId: String) {
        _homeStationId.value = stationId
        _favoriteStationIds.update { it + stationId }
    }

    fun toggleFavoriteRoute(origin: Station, destination: Station) {
        _favoriteRoutes.update { current ->
            val existing = current.find { it.origin.id == origin.id && it.destination.id == destination.id }
            if (existing != null) current - existing
            else current + FavoriteRoute("fr-${System.currentTimeMillis()}", origin, destination)
        }
    }

    fun isRouteFavorite(originId: String, destinationId: String): Boolean {
        return _favoriteRoutes.value.any { it.origin.id == originId && it.destination.id == destinationId }
    }

    suspend fun refresh(stationId: String, date: LocalDate): List<LiveAlert> {
        // Simulate network refresh.
        delay(900)
        val newAlerts = mutableListOf<LiveAlert>()
        val station = MockData.stationById(stationId)

        // Mutate cached boards to simulate live updates.
        listOf(BoardType.DEPARTURES, BoardType.ARRIVALS).forEach { type ->
            val key = cacheKey(stationId, type, date)
            val current = boardCache[key] ?: MockData.boardFor(station, type, date)

            val upcoming = current.indices.filter { index ->
                val entry = current[index]
                MockData.deriveStatus(date, entry.actualTime, entry.delayMinutes, entry.status == ServiceStatus.CANCELLED, type).let { !it.isArchive && it != ServiceStatus.CANCELLED }
            }
            val bumpIndices = upcoming.shuffled().take(3).toSet()
            val platformIndex = upcoming.shuffled().firstOrNull()

            val updated = current.mapIndexed { index, entry ->
                val derived = MockData.deriveStatus(
                    date, entry.actualTime, entry.delayMinutes,
                    entry.status == ServiceStatus.CANCELLED, type
                )
                if (derived.isArchive || derived == ServiceStatus.CANCELLED) {
                    return@mapIndexed entry.copy(status = derived, train = entry.train.copy(status = derived))
                }
                val bump = if (index in bumpIndices) Random.nextInt(1, 4) else 0
                val newDelay = (entry.delayMinutes + bump).coerceAtMost(25)
                val platformChanged = entry.platformChanged || (index == platformIndex && Random.nextInt(100) < 40)
                val newPlatform = if (platformChanged && !entry.platformChanged) {
                    ((entry.platform.toIntOrNull() ?: 1) + 1).toString()
                } else {
                    entry.platform
                }
                if (platformChanged && !entry.platformChanged) {
                    newAlerts += LiveAlert(
                        id = "al-${type.name}-${System.currentTimeMillis()}-$index",
                        type = AlertType.PLATFORM_CHANGE,
                        trainLabel = entry.train.title,
                        platformFrom = entry.platform,
                        platformTo = newPlatform
                    )
                }
                if (bump > 0) {
                    newAlerts += LiveAlert(
                        id = "al-d-${type.name}-${System.currentTimeMillis()}-$index",
                        type = AlertType.DELAY,
                        trainLabel = entry.train.title,
                        delayMinutes = newDelay
                    )
                }
                val actual = entry.time.plusMinutes(newDelay.toLong())
                val newStatus = MockData.deriveStatus(date, actual, newDelay, false, type)
                entry.copy(
                    delayMinutes = newDelay,
                    status = newStatus,
                    actualTime = actual,
                    platformChanged = platformChanged,
                    platform = newPlatform,
                    train = entry.train.copy(
                        delayMinutes = newDelay,
                        status = newStatus,
                        actualTime = actual,
                        platformChanged = platformChanged,
                        platform = newPlatform
                    )
                )
            }
            updated.forEach { knownTrains[it.train.id] = it.train }
            boardCache[key] = updated
        }
        _lastUpdated.value = RailwayClock.nowDateTime()
        if (newAlerts.isNotEmpty()) {
            _alerts.update { (newAlerts + it).take(8) }
        }
        return newAlerts
    }

    fun dismissAlert(id: String) {
        _alerts.update { it.filterNot { a -> a.id == id } }
    }

    fun clearAlerts() {
        _alerts.value = emptyList()
    }

    fun lastUpdatedTime(): String =
        _lastUpdated.value.format(DateTimeFormatter.ofPattern("HH:mm:ss"))
}

