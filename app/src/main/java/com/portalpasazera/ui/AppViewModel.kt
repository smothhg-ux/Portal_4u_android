package com.portalpasazera.ui

import com.portalpasazera.data.RailwayClock
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.portalpasazera.BuildConfig
import com.portalpasazera.data.CompanyProcessing
import com.portalpasazera.data.CompanyRules
import com.portalpasazera.data.DataSourceStatus
import com.portalpasazera.data.RemoteScheduleRepository
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.data.BoardType
import com.portalpasazera.data.Carrier
import com.portalpasazera.data.FavoriteRoute
import com.portalpasazera.data.LiveAlert
import com.portalpasazera.data.MockData
import com.portalpasazera.data.RouteConnection
import com.portalpasazera.data.Station
import com.portalpasazera.data.StationBoardEntry
import com.portalpasazera.data.TrainCategory
import com.portalpasazera.data.TrainRepository
import com.portalpasazera.data.TrainService
import com.portalpasazera.data.UserTrips
import com.portalpasazera.data.TrackedTrip
import com.portalpasazera.data.RemotePlanner
import com.portalpasazera.alerts.TripAlertWorker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.glance.appwidget.updateAll
import com.portalpasazera.widget.NextDepartureWidget
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class BoardPeriod { PAST, NOW, FUTURE, ALL }

enum class TimeOfDay(val startHour: Int, val endHour: Int) {
    ALL_DAY(0, 24),
    NIGHT(0, 6),
    MORNING(6, 12),
    AFTERNOON(12, 18),
    EVENING(18, 24)
}

data class BoardUiState(
    val selectedStation: Station = MockData.stationById("waw-c"),
    val boardType: BoardType = BoardType.DEPARTURES,
    val query: String = "",
    val suggestions: List<Station> = emptyList(),
    val selectedCategories: Set<TrainCategory> = emptySet(),
    val selectedCarrierIds: Set<String> = emptySet(),
    val availableCategories: List<TrainCategory> = emptyList(),
    val availableCarriers: List<Carrier> = emptyList(),
    val selectedDate: LocalDate = RailwayClock.today(),
    val period: BoardPeriod = BoardPeriod.NOW,
    val timeOfDay: TimeOfDay = TimeOfDay.ALL_DAY,
    val sortByActual: Boolean = true,
    val entries: List<StationBoardEntry> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoading: Boolean = false,
    val sourceStatus: DataSourceStatus = DataSourceStatus.NO_SOURCE,
    val diagnostics: String = "",
    val lastUpdated: String = "",
    val atStationMode: Boolean = false
) {
    val isToday: Boolean get() = selectedDate == RailwayClock.today()
}

data class PlannerUiState(
    val origin: Station? = MockData.stationById("waw-c"),
    val destination: Station? = MockData.stationById("krk"),
    val originQuery: String = MockData.stationById("waw-c").name,
    val destinationQuery: String = MockData.stationById("krk").name,
    val originSuggestions: List<Station> = emptyList(),
    val destinationSuggestions: List<Station> = emptyList(),
    val activeField: PlannerField? = null,
    val date: LocalDate = RailwayClock.today(),
    val time: LocalTime = RailwayClock.now().withSecond(0).withNano(0),
    val results: List<RouteConnection> = emptyList(),
    val hasSearched: Boolean = false,
    val isSearching: Boolean = false,
    val source: DataSourceStatus = DataSourceStatus.NO_SOURCE
)

enum class PlannerField { ORIGIN, DESTINATION }

class AppViewModel(application: Application, private val settings: SettingsRepository) : AndroidViewModel(application) {
    private val repo = TrainRepository()
    private val plannerRemote = RemotePlanner(application)
    private var plannerJob: Job? = null
    private var boardSearchJob: Job? = null
    private var originSearchJob: Job? = null
    private var destinationSearchJob: Job? = null
    private val trips = UserTrips(application)
    val trackedTrips = trips.tracked.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val savedRoutes = trips.routes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val homeStation = trips.home.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val remote = RemoteScheduleRepository(
        baseUrl = BuildConfig.SCHEDULE_API_BASE_URL,
        apiToken = BuildConfig.SCHEDULE_API_TOKEN,
        tokenHeader = BuildConfig.SCHEDULE_API_TOKEN_HEADER,
        userAgent = BuildConfig.SCHEDULE_API_USER_AGENT,
        extraHeaders = RemoteScheduleRepository.parseHeaders(BuildConfig.SCHEDULE_API_HEADERS),
        adapterId = BuildConfig.SCHEDULE_API_ADAPTER,
        cacheDir = File(application.filesDir, "schedule_cache")
    )

    private var boardJob: Job? = null

    /** Unfiltered services of the current board, kept so filters can re-apply instantly. */
    private var rawEntries: List<StationBoardEntry> = emptyList()
    private var nextDayEntries: List<StationBoardEntry> = emptyList()

    private val _board = MutableStateFlow(BoardUiState(isLoading = remote.isConfigured))
    val board: StateFlow<BoardUiState> = _board.asStateFlow()

    private val _planner = MutableStateFlow(PlannerUiState())
    val planner: StateFlow<PlannerUiState> = _planner.asStateFlow()

    val favoriteStationIds: StateFlow<Set<String>> = repo.favoriteStationIds
    val homeStationId: StateFlow<String> = homeStation.map { it?.id ?: "waw-c" }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "waw-c")
    val favoriteRoutes: StateFlow<List<FavoriteRoute>> = savedRoutes
    val alerts: StateFlow<List<LiveAlert>> = repo.alerts

    private val favoriteDetails = mutableMapOf<String, Station>()
    private val _selectedTrain = MutableStateFlow<TrainService?>(null)
    val selectedTrain: StateFlow<TrainService?> = _selectedTrain.asStateFlow()

    init {
        _board.update { it.copy(sortByActual = settings.sortByActual.value) }
        loadBoard()
        searchRoutes()
        viewModelScope.launch {
            combine(
                settings.groupIntercity,
                settings.splitIntercity,
                settings.visibleCompanies,
                settings.companyLimit
            ) { _, _, _, _ -> Unit }.collect { rebuildEntries() }
        }
    }

    fun onBoardQueryChange(query: String) {
        _board.update {
            it.copy(
                query = query,
                suggestions = stationSuggestions(query, repo.searchStations(query))
            )
        }
        boardSearchJob?.cancel()
        if (remote.isConfigured && query.trim().length >= 2) boardSearchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(300)
            val found = plannerRemote.stations(query)
            if (found.isNotEmpty()) _board.update { if (it.query == query) it.copy(suggestions = stationSuggestions(query, found)) else it }
        }
    }

    fun selectStation(station: Station) {
        boardSearchJob?.cancel()
        _board.update {
            it.copy(
                selectedStation = station,
                query = "",
                suggestions = emptyList(),
                selectedCategories = emptySet(),
                selectedCarrierIds = emptySet(),
                period = BoardPeriod.NOW
            )
        }
        loadBoard()
    }

    fun toggleCategory(category: TrainCategory) {
        _board.update { state ->
            val next = if (category in state.selectedCategories) state.selectedCategories - category else state.selectedCategories + category
            state.copy(selectedCategories = next)
        }
        rebuildEntries()
    }

    fun clearCategoryFilters() {
        _board.update { it.copy(selectedCategories = emptySet()) }
        rebuildEntries()
    }

    fun toggleCarrier(carrierId: String) {
        _board.update { state ->
            val next = if (carrierId in state.selectedCarrierIds) {
                state.selectedCarrierIds - carrierId
            } else {
                state.selectedCarrierIds + carrierId
            }
            state.copy(selectedCarrierIds = next)
        }
        rebuildEntries()
    }

    fun clearCarrierFilters() {
        _board.update { it.copy(selectedCarrierIds = emptySet()) }
        rebuildEntries()
    }

    fun clearBoardFilters() {
        _board.update { it.copy(selectedCarrierIds = emptySet(), selectedCategories = emptySet()) }
        rebuildEntries()
    }

    fun toggleAtStationMode() {
        _board.update { it.copy(atStationMode = !it.atStationMode) }
    }

    fun setBoardDate(date: LocalDate) {
        _board.update { it.copy(selectedDate = date, selectedCarrierIds = emptySet(), selectedCategories = emptySet(),
            period = BoardPeriod.NOW, timeOfDay = TimeOfDay.ALL_DAY) }
        loadBoard()
    }

    fun shiftBoardDate(days: Long) {
        setBoardDate(_board.value.selectedDate.plusDays(days))
    }

    fun setBoardPeriod(period: BoardPeriod) {
        val previous = _board.value.period
        _board.update { it.copy(period = period, timeOfDay = if (period == BoardPeriod.NOW) TimeOfDay.ALL_DAY else it.timeOfDay) }
        if (_board.value.isToday && (previous == BoardPeriod.NOW) != (period == BoardPeriod.NOW)) loadBoard()
        else rebuildEntries()
    }

    fun setTimeOfDay(timeOfDay: TimeOfDay) {
        _board.update { it.copy(timeOfDay = timeOfDay) }
        if (_board.value.isToday && timeOfDay != TimeOfDay.ALL_DAY && _board.value.period == BoardPeriod.NOW) {
            setBoardPeriod(BoardPeriod.ALL)
        } else rebuildEntries()
    }

    /** Empty-state shortcut: drop the period/time filters and show the whole day. */
    fun showFullDay() {
        _board.update { it.copy(timeOfDay = TimeOfDay.ALL_DAY) }
        setBoardPeriod(BoardPeriod.ALL)
    }

    fun setSortByActual(value: Boolean) {
        settings.setSortByActual(value)
        _board.update { it.copy(sortByActual = value) }
        rebuildEntries()
    }

    fun refreshBoard() {
        val state = _board.value
        if (!remote.isConfigured) {
            viewModelScope.launch {
                _board.update { it.copy(isRefreshing = true) }
                repo.refresh(state.selectedStation.id, state.selectedDate)
                loadBoard()
                _board.update { it.copy(isRefreshing = false, lastUpdated = repo.lastUpdatedTime()) }
            }
            return
        }
        boardJob?.cancel()
        boardJob = viewModelScope.launch {
            _board.update { it.copy(isRefreshing = true) }
            fetchRemoteBoard(
                station = state.selectedStation,
                type = state.boardType,
                date = state.selectedDate
            )
        }
    }

    private fun loadBoard() {
        val state = _board.value
        boardJob?.cancel()
        if (!remote.isConfigured) {
            val all = repo.getBoard(state.selectedStation.id, state.boardType, state.selectedDate)
            rawEntries = all
            nextDayEntries = emptyList()
            _board.update {
                it.copy(
                    availableCarriers = all.map { entry -> entry.train.carrier }.distinctBy { carrier -> carrier.id },
                    sourceStatus = DataSourceStatus.NO_SOURCE,
                    diagnostics = "source: not configured (demo board)\n" +
                        "station: ${state.selectedStation.id} / ${state.selectedStation.name}\n" +
                        "date: ${state.selectedDate}\ndirection: ${state.boardType.name}",
                    isLoading = false,
                    isRefreshing = false
                )
            }
            rebuildEntries()
            return
        }
        rawEntries = emptyList()
        nextDayEntries = emptyList()
        boardJob = viewModelScope.launch {
            _board.update { it.copy(entries = emptyList(), isLoading = true, isRefreshing = false) }
            fetchRemoteBoard(
                station = state.selectedStation,
                type = state.boardType,
                date = state.selectedDate
            )
        }
    }

    private suspend fun fetchRemoteBoard(station: Station, type: BoardType, date: LocalDate) {
        val result = remote.fetchBoard(station, type, date, fullDay = date != RailwayClock.today() || _board.value.period != BoardPeriod.NOW)
        if (BuildConfig.DEBUG && result.diagnostics.isNotBlank()) {
            Log.d("ScheduleApi", result.diagnostics)
        }
        result.entries.forEach { entry -> repo.rememberTrain(entry.train) }
        val (nextDayTail, nextDayStatus) = fetchNextDayTail(station, type, date)
        nextDayTail.forEach { entry -> repo.rememberTrain(entry.train) }
        val current = _board.value
        if (current.selectedStation.id != station.id ||
            current.boardType != type ||
            current.selectedDate != date
        ) {
            return
        }
        rawEntries = result.entries
        nextDayEntries = nextDayTail
        _board.update {
            it.copy(
                availableCarriers = (result.entries + nextDayTail)
                    .map { entry -> entry.train.carrier }
                    .distinctBy { carrier -> carrier.id },
                sourceStatus = if (nextDayStatus == DataSourceStatus.CACHE) DataSourceStatus.CACHE else result.status,
                diagnostics = result.diagnostics,
                isLoading = false,
                isRefreshing = false,
                lastUpdated = if (result.status == DataSourceStatus.LIVE) {
                    RailwayClock.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                } else {
                    ""
                }
            )
        }
        rebuildEntries()
    }

    /** Re-applies filters, company rules, sorting and limits to the raw board. */
    private fun rebuildEntries() {
        val state = _board.value
        val tail = if (state.period == BoardPeriod.NOW && state.isToday) nextDayEntries else emptyList()
        val filtered = filterEntries(rawEntries, state) + filterCommon(tail, state)
        val processed = CompanyRules.process(
            filtered,
            CompanyProcessing(
                sortByActual = state.sortByActual,
                groupIntercity = settings.groupIntercity.value,
                splitIntercity = settings.splitIntercity.value,
                visibleCompanyIds = settings.visibleCompanies.value,
                limitPerCompany = settings.companyLimit.value
            )
        )
        val choices = state.copy(selectedCategories = emptySet(), selectedCarrierIds = emptySet())
        val window = filterEntries(rawEntries, choices) + filterCommon(tail, choices)
        val visible = window.filter { entry ->
            val ids = settings.visibleCompanies.value
            ids.isEmpty() || CompanyRules.companyFor(entry.train, settings.groupIntercity.value, settings.splitIntercity.value).id in ids
        }
        val carriers = visible.map { it.train.carrier } + state.availableCarriers.filter { it.id in state.selectedCarrierIds }
        val scoped = if (state.selectedCarrierIds.isEmpty()) visible else
            visible.filter { it.train.carrier.id in state.selectedCarrierIds }
        _board.update { it.copy(entries = processed,
            availableCarriers = carriers.distinctBy { c -> c.id },
            availableCategories = categoryChoices(scoped, state.selectedCategories)) }
    }

    /**
     * Between 22:00 and midnight the "Now" window crosses into the next day.
     * Those services live on the next day's board, so fetch its head and append
     * it after today's remaining departures.
     */
    private suspend fun fetchNextDayTail(
        station: Station,
        type: BoardType,
        date: LocalDate
    ): Pair<List<StationBoardEntry>, DataSourceStatus?> {
        val state = _board.value
        if (!state.isToday || state.period != BoardPeriod.NOW) return emptyList<StationBoardEntry>() to null
        val nowMinutes = RailwayClock.now().let { it.hour * 60 + it.minute }
        val overflow = nowMinutes + 120 - 24 * 60
        if (overflow <= 0) return emptyList<StationBoardEntry>() to null
        val next = remote.fetchBoard(station, type, date.plusDays(1))
        if (next.status == DataSourceStatus.OFFLINE || next.status == DataSourceStatus.NO_SOURCE) {
            return emptyList<StationBoardEntry>() to null
        }
        val tail = next.entries.filter { it.actualTime.hour * 60 + it.actualTime.minute <= overflow }
        return tail to next.status
    }

    private fun filterEntries(all: List<StationBoardEntry>, state: BoardUiState): List<StationBoardEntry> {
        val periodFiltered = if (state.isToday) filterPeriod(all, state) else all
        return filterCommon(periodFiltered, state)
    }

    private fun filterPeriod(all: List<StationBoardEntry>, state: BoardUiState): List<StationBoardEntry> {
        val nowMinutes = RailwayClock.now().let { it.hour * 60 + it.minute }
        return when (state.period) {
            BoardPeriod.ALL -> all
            BoardPeriod.PAST -> all.filter { it.actualTime.hour * 60 + it.actualTime.minute < nowMinutes }
            BoardPeriod.NOW -> all.filter {
                val m = it.actualTime.hour * 60 + it.actualTime.minute
                m >= nowMinutes && m <= (nowMinutes + 120).coerceAtMost(24 * 60)
            }
            BoardPeriod.FUTURE -> all.filter {
                val m = it.actualTime.hour * 60 + it.actualTime.minute
                m > (nowMinutes + 120).coerceAtMost(24 * 60)
            }
        }
    }

    private fun filterCommon(all: List<StationBoardEntry>, state: BoardUiState): List<StationBoardEntry> {
        var filtered = all
        if (state.timeOfDay != TimeOfDay.ALL_DAY) {
            filtered = filtered.filter { it.time.hour in state.timeOfDay.startHour until state.timeOfDay.endHour }
        }
        if (state.selectedCategories.isNotEmpty()) {
            filtered = filtered.filter { it.train.category in state.selectedCategories }
        }
        if (state.selectedCarrierIds.isNotEmpty()) {
            filtered = filtered.filter { it.train.carrier.id in state.selectedCarrierIds }
        }
        return filtered
    }

    fun enrichMapTrain() {
        val train = _selectedTrain.value ?: return
        viewModelScope.launch {
            val updated = try { com.portalpasazera.data.TripDetails.enrich(train) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { return@launch }
            repo.rememberTrain(updated)
            if (_selectedTrain.value?.id == updated.id) _selectedTrain.value = updated
        }
    }
    fun selectMapTrain(train: TrainService) {
        repo.rememberTrain(train)
        _selectedTrain.value = train
    }

    fun selectTrain(entry: StationBoardEntry) {
        _selectedTrain.value = entry.train
    }

    fun selectTrainById(id: String) {
        _selectedTrain.value = repo.getTrainById(id)
    }

    suspend fun openWidgetTrip(id: String): Boolean {
        val station = trips.home.first() ?: MockData.stationById("waw-c")
        val result = remote.fetchBoard(station, BoardType.DEPARTURES, RailwayClock.today())
        val train = result.entries.find { it.train.id == id }?.train ?: return false
        repo.rememberTrain(train)
        _selectedTrain.value = train
        return true
    }

    fun clearSelectedTrain() {
        _selectedTrain.value = null
    }

    /**
     * Some sources only return a two-stop summary on the board; when the
     * details screen opens, load the full trip once.
     */
    fun enrichSelectedTrain() {
        val train = _selectedTrain.value ?: return
        if (train.stops.size > 2 || !remote.isConfigured) return
        viewModelScope.launch {
            val stops = remote.fetchStops(train) ?: return@launch
            if (stops.size <= train.stops.size) return@launch
            val updated = train.copy(stops = stops)
            repo.rememberTrain(updated)
            if (_selectedTrain.value?.id == updated.id) {
                _selectedTrain.value = updated
            }
        }
    }

    fun toggleFavoriteStation(stationId: String) {
        if (isFavoriteStation(stationId)) favoriteDetails.remove(stationId)
        else favoriteDetails[stationId] = stationById(stationId) ?: return
        repo.toggleFavoriteStation(stationId)
    }

    fun setHomeStation(stationId: String) {
        val station = stationById(stationId) ?: return
        repo.setHomeStation(stationId)
        viewModelScope.launch {
            trips.setHome(station)
            NextDepartureWidget().updateAll(getApplication<Application>())
        }
    }

    fun isFavoriteStation(stationId: String): Boolean = stationId in favoriteStationIds.value

    fun isTracked(train: TrainService): Boolean = trackedTrips.value.any {
        it.id == train.id && it.date == (train.serviceDate ?: RailwayClock.today())
    }

    fun toggleTracking(train: TrainService) {
        val app = getApplication<Application>()
        val board = _board.value
        val date = train.serviceDate ?: RailwayClock.today()
        val station = if (repo.getTrainById(train.id) != null && board.entries.any { it.train.id == train.id })
            board.selectedStation else train.origin
        viewModelScope.launch {
            trips.updateTracked { current ->
                val old = current.find { it.id == train.id && it.date == date }
                if (old != null) current - old else current + TrackedTrip(train.id, train.title, station, date,
                    train.delayMinutes, train.platform, boardType = train.boardType)
            }
            if (trips.tracked.first().isEmpty()) TripAlertWorker.cancel(app) else TripAlertWorker.schedule(app)
        }
    }

    // Planner
    private fun invalidatePlanner() {
        plannerJob?.cancel()
        _planner.update { it.copy(results = emptyList(), isSearching = false, hasSearched = false,
            source = DataSourceStatus.NO_SOURCE) }
    }

    fun onPlannerOriginChange(value: String) {
        invalidatePlanner()
        _planner.update {
            it.copy(
                originQuery = value,
                origin = null,
                originSuggestions = stationSuggestions(value, repo.searchStations(value)),
                activeField = PlannerField.ORIGIN
            )
        }
        originSearchJob?.cancel()
        if (remote.isConfigured && value.trim().length >= 2) originSearchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(300)
            val found = plannerRemote.stations(value)
            if (found.isNotEmpty()) _planner.update { if (it.originQuery == value) it.copy(originSuggestions = stationSuggestions(value, found)) else it }
        }
    }

    fun onPlannerDestinationChange(value: String) {
        invalidatePlanner()
        _planner.update {
            it.copy(
                destinationQuery = value,
                destination = null,
                destinationSuggestions = stationSuggestions(value, repo.searchStations(value)),
                activeField = PlannerField.DESTINATION
            )
        }
        destinationSearchJob?.cancel()
        if (remote.isConfigured && value.trim().length >= 2) destinationSearchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(300)
            val found = plannerRemote.stations(value)
            if (found.isNotEmpty()) _planner.update { if (it.destinationQuery == value) it.copy(destinationSuggestions = stationSuggestions(value, found)) else it }
        }
    }

    fun selectPlannerStation(station: Station, field: PlannerField) {
        invalidatePlanner()
        _planner.update {
            when (field) {
                PlannerField.ORIGIN -> it.copy(
                    origin = station,
                    originQuery = station.name,
                    originSuggestions = emptyList(),
                    activeField = null
                )
                PlannerField.DESTINATION -> it.copy(
                    destination = station,
                    destinationQuery = station.name,
                    destinationSuggestions = emptyList(),
                    activeField = null
                )
            }
        }
    }

    fun swapPlannerStations() {
        invalidatePlanner()
        _planner.update {
            it.copy(
                origin = it.destination,
                destination = it.origin,
                originQuery = it.destinationQuery,
                destinationQuery = it.originQuery,
                originSuggestions = emptyList(),
                destinationSuggestions = emptyList()
            )
        }
    }

    fun setPlannerTime(hour: Int, minute: Int) {
        invalidatePlanner()
        _planner.update { it.copy(time = LocalTime.of(hour, minute)) }
    }

    fun setPlannerDate(date: LocalDate) {
        invalidatePlanner()
        _planner.update { it.copy(date = date) }
    }

    fun searchRoutes() {
        val state = _planner.value
        val origin = state.origin ?: MockData.stations.find { it.name.equals(state.originQuery, true) }
        val destination = state.destination ?: MockData.stations.find { it.name.equals(state.destinationQuery, true) }
        if (origin == null || destination == null) {
            _planner.update { it.copy(hasSearched = true, results = emptyList()) }
            return
        }
        plannerJob?.cancel()
        plannerJob = viewModelScope.launch {
            _planner.update { it.copy(isSearching = true, origin = origin, destination = destination) }
            val result = plannerRemote.search(origin, destination, state.date, state.time)
            result.connections.flatMap { it.legs }.forEach { repo.rememberTrain(it.train) }
            _planner.update { it.copy(results = result.connections, source = result.source, hasSearched = true, isSearching = false) }
        }
    }

    fun useFavoriteRoute(route: FavoriteRoute) {
        _planner.update {
            it.copy(
                origin = route.origin,
                destination = route.destination,
                originQuery = route.origin.name,
                destinationQuery = route.destination.name,
                activeField = null
            )
        }
        searchRoutes()
    }

    fun toggleFavoriteRoute(origin: Station, destination: Station) {
        viewModelScope.launch { trips.toggleRoute(origin, destination) }
    }

    fun isRouteFavorite(originId: String, destId: String): Boolean = favoriteRoutes.value.any {
        it.origin.id == originId && it.destination.id == destId
    }

    fun dismissAlert(id: String) = repo.dismissAlert(id)
    fun clearAlerts() = repo.clearAlerts()

    fun stationById(id: String): Station? = homeStation.value?.takeIf { it.id == id }
        ?: _board.value.selectedStation.takeIf { it.id == id } ?: favoriteDetails[id]
        ?: repo.getStations().firstOrNull { it.id == id }
}


