package com.portalpasazera.ui.screens

import com.portalpasazera.data.RailwayClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import com.portalpasazera.ui.boardEntrance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.portalpasazera.BuildConfig
import com.portalpasazera.R
import com.portalpasazera.data.Carrier
import com.portalpasazera.data.CompanyRules
import com.portalpasazera.data.DataSourceStatus
import com.portalpasazera.data.ServiceStatus
import com.portalpasazera.data.Station
import com.portalpasazera.data.StationBoardEntry
import com.portalpasazera.data.RarityTier
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.data.TrainCategory
import com.portalpasazera.data.TrainTitleFormatter
import com.portalpasazera.data.TrainService
import com.portalpasazera.data.TrainRarityCatalog
import com.portalpasazera.ui.AppViewModel
import com.portalpasazera.ui.BoardPeriod
import com.portalpasazera.ui.TimeOfDay
import com.portalpasazera.ui.components.DataSourceBadge
import com.portalpasazera.ui.components.EmptyState
import com.portalpasazera.ui.components.PlatformBadge
import com.portalpasazera.ui.components.PortalCard
import com.portalpasazera.ui.components.portalHaze
import com.portalpasazera.ui.components.refractedGlass
import com.portalpasazera.ui.components.LocalHazeState
import com.portalpasazera.ui.components.fmt
import com.portalpasazera.ui.components.RarityBadge
import com.portalpasazera.ui.components.StatusPill
import com.portalpasazera.ui.components.StopMapSheet
import com.portalpasazera.ui.components.TimePair
import com.portalpasazera.ui.components.TrainCategoryBadge
import com.portalpasazera.ui.components.tabular
import com.portalpasazera.ui.theme.PortalMotion
import com.portalpasazera.ui.theme.PortalTheme
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.rememberScrollState
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    planner: ()->Unit,
    viewModel: AppViewModel,
    settings: SettingsRepository,
    onTrainClick: (String) -> Unit
) {
    val trackingAction = com.portalpasazera.ui.components.rememberTrackingAction(viewModel)
    val tracked by viewModel.trackedTrips.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    // LazyColumn can build its intervals after the next emission. Capture one snapshot for both rows and keys.
    val state = viewModel.board.collectAsStateWithLifecycle().value
    val keys = remember(state.entries) { com.portalpasazera.ui.departureKeys(state.entries) }
    val nameFirst by settings.nameFirst.collectAsStateWithLifecycle()
    val favoriteStationIds by viewModel.favoriteStationIds.collectAsStateWithLifecycle()
    val homeStationId by viewModel.homeStationId.collectAsStateWithLifecycle()
    val homeStation by viewModel.homeStation.collectAsStateWithLifecycle()
    val isFavorite = state.selectedStation.id in favoriteStationIds
    val isHome = state.selectedStation.id == homeStationId
    var showDateDialog by remember { mutableStateOf(false) }
    var filtersOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var stopMapTrain by remember { mutableStateOf<TrainService?>(null) }
    val locale = LocalConfiguration.current.locales[0]
    val shortDateFormatter = remember(locale) { DateTimeFormatter.ofPattern("dd MMM", locale) }

    if (showDateDialog) {
        AlertDialog(
            onDismissRequest = { showDateDialog = false },
            confirmButton = {},
            title = { Text(stringResource(R.string.board_pick_date)) },
            text = {
                Column {
                    listOf(-1L, 0L, 1L).forEach { offset ->
                        val date = RailwayClock.today().plusDays(offset)
                        val label = when (offset) {
                            -1L -> stringResource(R.string.board_date_yesterday)
                            0L -> stringResource(R.string.board_date_today)
                            else -> stringResource(R.string.board_date_tomorrow)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setBoardDate(date)
                                    showDateDialog = false
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.weight(1f))
                            Text(
                                date.format(shortDateFormatter),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.refreshBoard() },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = com.portalpasazera.ui.components.Grid.listEnd)
        ) {
            item {
                val home = homeStation
                if (home != null && home.id != state.selectedStation.id) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectStation(home)
                        },
                        modifier = Modifier.padding(start = 16.dp)
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.board_home_station) + " · " + home.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                BoardHeader(
                    planner = planner,
                    station = state.selectedStation,
                    isFavorite = isFavorite,
                    isHome = isHome,
                    lastUpdated = state.lastUpdated,
                    sourceStatus = state.sourceStatus,
                    isLoading = state.isLoading,
                    atStationMode = state.atStationMode,
                    onToggleFavorite = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viewModel.toggleFavoriteStation(state.selectedStation.id) },
                    onSetHome = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viewModel.setHomeStation(state.selectedStation.id) },
                    onToggleAtStation = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viewModel.toggleAtStationMode() },
                    onRefresh = { viewModel.refreshBoard() }
                )
            }

            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StationSearch(
                        query = state.query,
                        onQueryChange = viewModel::onBoardQueryChange,
                        suggestions = state.suggestions,
                        onSelect = viewModel::selectStation,
                        modifier = Modifier.weight(1f)
                    )
                    val scheme = MaterialTheme.colorScheme
                    val filtered = state.selectedCarrierIds.isNotEmpty() || state.selectedCategories.isNotEmpty() ||
                        state.period != BoardPeriod.NOW || state.timeOfDay != TimeOfDay.ALL_DAY || !state.sortByActual
                    IconButton(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        filtersOpen = !filtersOpen
                    }, modifier = Modifier.size(56.dp).clip(RoundedCornerShape(20.dp))
                            .background(if (filtersOpen || filtered) scheme.primary else scheme.primaryContainer)) {
                        Icon(Icons.Rounded.Tune, stringResource(R.string.map_filter),
                            tint = if (filtersOpen || filtered) scheme.onPrimary else scheme.primary)
                    }
                }
            }

            if (filtersOpen || !state.isToday) {
                item {
                    Spacer(Modifier.height(10.dp))
                    BoardDateNav(
                        date = state.selectedDate,
                        onPrev = { viewModel.shiftBoardDate(-1) },
                        onNext = { viewModel.shiftBoardDate(1) },
                        onPick = { showDateDialog = true }
                    )
                }
            }

            if (filtersOpen) {
                item {
                    Spacer(Modifier.height(6.dp))
                    PeriodAndTimeFilters(
                        showPeriod = state.isToday,
                        period = state.period,
                        onPeriod = viewModel::setBoardPeriod,
                        timeOfDay = state.timeOfDay,
                        onTimeOfDay = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viewModel.setTimeOfDay(it) },
                        sortByActual = state.sortByActual,
                        onSortChange = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viewModel.setSortByActual(it) }
                    )
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    CombinedFilters(
                        carriers = state.availableCarriers.takeIf {
                            it.size > 1 || state.selectedCarrierIds.isNotEmpty()
                        }.orEmpty(),
                        categories = state.availableCategories,
                        selectedCarriers = state.selectedCarrierIds,
                        onToggleCarrier = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viewModel.toggleCarrier(it) },
                        selectedCategories = state.selectedCategories,
                        onToggleCategory = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); viewModel.toggleCategory(it) },
                        onClearAll = viewModel::clearBoardFilters
                    )
                }
            }

            if (state.atStationMode && state.isToday) {
                val nowTime = RailwayClock.now()
                val next = state.entries.firstOrNull {
                    !it.status.isArchive &&
                        it.status != ServiceStatus.CANCELLED &&
                        !it.actualTime.isBefore(nowTime)
                }
                if (next != null) {
                    item {
                        Spacer(Modifier.height(16.dp))
                        AtStationCard(
                            entry = next,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onTrainClick(next.train.id) },
                            modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge)
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.board_tab_departures),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = pluralStringResource(R.plurals.board_trains_count, state.entries.size, state.entries.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            if (state.entries.isEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (state.sourceStatus == DataSourceStatus.OFFLINE) {
                            EmptyState(
                                title = stringResource(R.string.data_source_offline_title),
                                message = stringResource(R.string.data_source_offline_message)
                            )
                        } else {
                            EmptyState(
                                title = stringResource(R.string.board_no_trains_title),
                                message = stringResource(R.string.board_no_trains_message)
                            )
                        }
                        Text(
                            stringResource(R.string.board_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = com.portalpasazera.ui.components.Grid.edge),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = state.period == BoardPeriod.ALL && state.timeOfDay == TimeOfDay.ALL_DAY,
                                    onClick = { viewModel.showFullDay() },
                                    label = { Text(stringResource(R.string.board_period_all)) },
                                    shape = RoundedCornerShape(999.dp)
                                )
                            }
                        }
                        if (BuildConfig.DEBUG && state.diagnostics.isNotBlank()) {
                            val clipboard = LocalClipboardManager.current
                            TextButton(
                                onClick = { clipboard.setText(AnnotatedString(state.diagnostics)) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.board_copy_diagnostics))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            } else {
                itemsIndexed(state.entries, key = { index, _ -> keys[index] }) { index, entry ->
                    Box(Modifier.boardEntrance(index).padding(horizontal = com.portalpasazera.ui.components.Grid.edge, vertical = 6.dp)) {
                        BoardRow(
                            entry = entry,
                            nameFirst = nameFirst,
                            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onTrainClick(entry.train.id) },
                            onStopMapClick = { stopMapTrain = entry.train },
                            tracked = tracked.any { it.id == entry.train.id && it.date == (entry.train.serviceDate ?: RailwayClock.today()) },
                            onTrack = { trackingAction(entry.train) },
                            onFavorite = {
                                // save the route as favorite
                                viewModel.toggleFavoriteRoute(entry.train.origin, entry.train.destination)
                            }
                        )
                    }
                }
            }
        }
    }

    stopMapTrain?.let { train ->
        StopMapSheet(train = train, onDismiss = { stopMapTrain = null })
    }
}

@Composable
private fun BoardHeader(
    planner: () -> Unit,
    station: Station,
    isFavorite: Boolean,
    isHome: Boolean,
    lastUpdated: String,
    sourceStatus: DataSourceStatus,
    isLoading: Boolean,
    atStationMode: Boolean,
    onToggleFavorite: () -> Unit,
    onSetHome: () -> Unit,
    onToggleAtStation: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .portalHaze(LocalHazeState.current, tint = MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = station.name,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )

                }
                Spacer(Modifier.height(4.dp))
                val firstLoad = isLoading && sourceStatus == DataSourceStatus.NO_SOURCE
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (firstLoad) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp
                        )
                    } else {
                        DataSourceBadge(status = sourceStatus)
                        Spacer(Modifier.width(8.dp))
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                    }
                    Text(
                        text = if (firstLoad) "" else when {
                            sourceStatus == DataSourceStatus.LIVE && lastUpdated.isNotBlank() ->
                                stringResource(R.string.board_updated_at, lastUpdated)
                            sourceStatus == DataSourceStatus.CACHE ->
                                stringResource(R.string.board_cache_hint)
                            sourceStatus == DataSourceStatus.OFFLINE ->
                                stringResource(R.string.board_offline_hint)
                            else -> stringResource(R.string.board_demo_hint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.board_refresh_cd))
                }
                val motion = com.portalpasazera.ui.LocalVision.current.animate
                val favoritePhase = androidx.compose.animation.core.animateFloatAsState(
                    if (isFavorite) 1f else 0f,
                    if (motion) androidx.compose.animation.core.spring(.5f,480f) else androidx.compose.animation.core.snap(),
                    label="Favorite"
                )
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = stringResource(R.string.board_favorite_station_cd),
                        modifier = Modifier.graphicsLayer {
                            val p = favoritePhase.value
                            rotationZ = p*72f
                            scaleX = 1f + .21f*kotlin.math.sin(p*Math.PI).toFloat()
                            scaleY = scaleX
                        },
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModePill(
                label = if (isHome) stringResource(R.string.board_home_station) else stringResource(R.string.board_set_home),
                icon = { Icon(Icons.Rounded.Home, null, modifier = Modifier.size(16.dp)) },
                selected = isHome,
                onClick = onSetHome
            )
            ModePill(
                label = if (atStationMode) stringResource(R.string.board_at_station_on) else stringResource(R.string.board_at_station_mode),
                icon = { Icon(Icons.Rounded.MyLocation, null, modifier = Modifier.size(16.dp)) },
                selected = atStationMode,
                onClick = onToggleAtStation
            )
            ModePill(
                label = stringResource(R.string.nav_planner),
                icon = { Icon(Icons.Rounded.Route, null, modifier = Modifier.size(16.dp)) },
                selected = false,
                onClick = planner
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModePill(
    label: String,
    icon: @Composable () -> Unit,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun StationSearch(
    query: String,
    onQueryChange: (String) -> Unit,
    suggestions: List<Station>,
    onSelect: (Station) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        GlassControl(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.board_search_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = if (query.isEmpty()) null else {
                { IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.board_clear_cd))
                }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(999.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = if (PortalTheme.isGlass) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = Color.Transparent
            )
        )
        }
        AnimatedVisibility(visible = suggestions.isNotEmpty()) {
            PortalCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    suggestions.forEach { station ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(station) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(station.name, style = MaterialTheme.typography.bodyLarge)
                                if (!station.city.equals(station.name, true)) Text(
                                    station.city,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassControl(modifier: Modifier, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haze = LocalHazeState.current
    Box(modifier.clip(RoundedCornerShape(999.dp))) {
        Box(Modifier.matchParentSize()
            .then(if (haze == null) Modifier else Modifier.refractedGlass(999.dp))
            .portalHaze(haze, 14.dp, scheme.surface))
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides scheme.onSurface, content = content)
    }
}

@Composable
private fun CombinedFilters(
    carriers: List<Carrier>,
    categories: List<TrainCategory>,
    selectedCarriers: Set<String>,
    onToggleCarrier: (String) -> Unit,
    selectedCategories: Set<TrainCategory>,
    onToggleCategory: (TrainCategory) -> Unit,
    onClearAll: () -> Unit
) {
    val hasSelection = selectedCarriers.isNotEmpty() || selectedCategories.isNotEmpty()
    if (!hasSelection && carriers.isEmpty() && categories.isEmpty()) return
    LazyRow(
        contentPadding = PaddingValues(horizontal = com.portalpasazera.ui.components.Grid.edge),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            PortalFilterChip(
                label = stringResource(R.string.common_all),
                selected = !hasSelection,
                onClick = onClearAll
            )
        }
        items(carriers, key = { "carrier-${it.id}" }) { carrier ->
            PortalFilterChip(
                label = CompanyRules.carrierLabel(carrier),
                selected = carrier.id in selectedCarriers,
                onClick = { onToggleCarrier(carrier.id) }
            )
        }
        if (carriers.isNotEmpty() && categories.isNotEmpty()) item(key = "filter-divider") {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }
        items(categories, key = { "category-${it.name}" }) { category ->
            PortalFilterChip(
                label = category.label,
                selected = category in selectedCategories,
                onClick = { onToggleCategory(category) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AtStationCard(
    entry: StationBoardEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableStateOf(RailwayClock.now()) }
    LaunchedEffect(entry.train.id, entry.actualTime) {
        while (true) {
            now = RailwayClock.now()
            delay(1000)
        }
    }
    val remaining = Duration.between(now, entry.actualTime).seconds.coerceAtLeast(0)
    val mins = remaining / 60
    val secs = remaining % 60
    val countdown = if (mins >= 60) {
        stringResource(R.string.duration_hours_minutes, (mins / 60).toInt(), (mins % 60).toInt())
    } else {
        String.format(LocalConfiguration.current.locales[0], "%d:%02d", mins, secs)
    }
    val s = PortalTheme.status
    val accent = when (entry.status) {
        ServiceStatus.DELAYED -> s.delay
        ServiceStatus.CANCELLED -> s.cancelled
        ServiceStatus.BOARDING -> s.boarding
        else -> MaterialTheme.colorScheme.primary
    }
    val changed = if (entry.platformChanged) " " + stringResource(R.string.platform_changed_suffix) else ""

    PortalCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tint = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.board_at_station_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                StatusPill(status = entry.status, delayMinutes = entry.delayMinutes)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = countdown,
                style = MaterialTheme.typography.displaySmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.board_at_station_until, entry.platform + changed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrainCategoryBadge(entry.train.category)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.board_train_to, entry.train.number, entry.destinationLabel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoardRow(
    entry: StationBoardEntry,
    nameFirst: Boolean,
    onClick: () -> Unit,
    onStopMapClick: () -> Unit,
    tracked: Boolean,
    onTrack: () -> Unit,
    onFavorite: () -> Unit
) {
    val dark = PortalTheme.isDark
    val textPrimary = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    val textSecondary = if (dark) Color(0xFF9AA7B0) else MaterialTheme.colorScheme.onSurfaceVariant
    val accent = statusAccent(entry.status, entry.delayMinutes)
    val rarity = TrainRarityCatalog.resolve(entry.train)
    val glass = PortalTheme.isGlass

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onFavorite()
                false
            } else false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val color by animateColorAsState(
                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                animationSpec = PortalMotion.colorSpec,
                label = "swipe"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(color)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.board_save_route),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true
    ) {
        PortalCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (glass) {
                            val center = androidx.compose.ui.geometry.Offset(0f, size.height / 2)
                            val radius = 92.dp.toPx()
                            drawCircle(
                                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                                    listOf(accent.copy(alpha = if (dark) .105f else .07f), accent.copy(alpha = 0f)),
                                    center, radius
                                ),
                                radius = radius, center = center
                            )
                        }
                        drawRoundRect(accent, topLeft = androidx.compose.ui.geometry.Offset(if (glass) 5.dp.toPx() else 0f, size.height * .22f),
                            size = androidx.compose.ui.geometry.Size(if (glass) 2.5.dp.toPx() else 4.dp.toPx(), size.height * .56f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
                    }
                    .padding(start = if (glass) 15.dp else 12.dp, end = 12.dp,
                        top = if (glass) 14.dp else 9.dp, bottom = if (glass) 14.dp else 9.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Center the whole time stack, including the scheduled time and delay.
                Column(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedContent(
                        targetState = entry.actualTime to entry.delayMinutes,
                        transitionSpec = {
                            slideInVertically(tween(180)) { it / 3 } togetherWith
                                slideOutVertically(tween(180)) { -it / 3 }
                        },
                        label = "effectiveTime"
                    ) { (time, _) ->
                        Text(
                            time.fmt(),
                            style = MaterialTheme.typography.headlineSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    if (entry.time != entry.actualTime) {
                        Text(
                            entry.time.fmt(),
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = textSecondary,
                            textDecoration = TextDecoration.LineThrough
                        )
                    }
                    if (entry.delayMinutes > 0) {
                        Text(
                            stringResource(R.string.delay_plus_min, entry.delayMinutes),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = accent
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                // ---- center: destination, service line, status ----
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        entry.destinationLabel.replace("-", "-\u200B"),
                        style = MaterialTheme.typography.titleMedium.copy(
                            lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = TrainTitleFormatter.format(entry.train.number, entry.train.name, nameFirst) +
                                " · " + CompanyRules.carrierLabel(entry.train.carrier),
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    StatusPill(
                        if (entry.delayMinutes > 0 && entry.status == ServiceStatus.ON_TIME)
                            ServiceStatus.DELAYED else entry.status,
                        entry.delayMinutes
                    )
                    if (entry.delayMinutes > 0 && entry.status != ServiceStatus.CANCELLED) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            entry.train.delayReason?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.delay_reason_unknown),
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (rarity != null && (rarity.explicit || rarity.rarity.tier != RarityTier.COMMON)) {
                        Spacer(Modifier.height(4.dp))
                        RarityBadge(tier = rarity.rarity.tier)
                    }
                }

                Spacer(Modifier.width(10.dp))

                // ---- right: platform + route icon ----
                Column(
                    modifier = Modifier.width(72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 3.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(stringResource(R.string.platform_short), style = MaterialTheme.typography.labelSmall,
                            color = textSecondary)
                        Text(entry.platform.ifBlank { "–" }, style = MaterialTheme.typography.titleLarge.tabular(),
                            fontWeight = FontWeight.Bold, color = if (entry.platformChanged) accent else textPrimary)
                    }
                    Row {
                    IconButton(onClick = onStopMapClick, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Route, contentDescription = stringResource(R.string.stop_map_title),
                            tint = textSecondary, modifier = Modifier.size(18.dp))
                    }
                    var menuOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.trip_actions), tint = textSecondary)
                        }
                        androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(if (tracked) R.string.stop_tracking else R.string.track_trip)) },
                                onClick = { menuOpen = false; onTrack() }
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

/** Status accent from the design spec (dark theme hexes). */
@Composable
private fun statusAccent(status: ServiceStatus, delayMinutes: Int): Color {
    val s = PortalTheme.status
    val dark = PortalTheme.isDark
    return when {
        status == ServiceStatus.CANCELLED -> if (dark) Color(0xFFF87171) else s.cancelled
        status.isArchive -> if (dark) Color(0xFF9AA7B0) else s.muted
        delayMinutes >= 20 -> if (dark) Color(0xFFF87171) else s.cancelled
        delayMinutes > 0 -> if (dark) Color(0xFFFFC45C) else s.delay
        else -> if (dark) Color(0xFF34D399) else s.onTime
    }
}

@Composable
private fun statusLine(entry: StationBoardEntry): String = when {
    entry.status == ServiceStatus.CANCELLED -> stringResource(R.string.status_cancelled)
    entry.status.isArchive -> archiveLabel(entry.status, entry.delayMinutes)
    entry.status == ServiceStatus.BOARDING -> stringResource(R.string.status_boarding)
    entry.delayMinutes > 0 -> stringResource(R.string.delay_plus_min, entry.delayMinutes) +
        " · " + (entry.train.delayReason?.takeIf { it.isNotBlank() } ?: stringResource(R.string.delay_reason_unknown))
    else -> stringResource(R.string.status_on_time)
}

@Composable
private fun archiveLabel(status: ServiceStatus, delayMinutes: Int): String = when (status) {
    ServiceStatus.DEPARTED -> stringResource(R.string.status_departed)
    ServiceStatus.ARRIVED -> stringResource(R.string.status_arrived)
    ServiceStatus.DEPARTED_DELAYED -> stringResource(R.string.status_departed_delayed, delayMinutes)
    ServiceStatus.ARRIVED_DELAYED -> stringResource(R.string.status_arrived_delayed, delayMinutes)
    else -> stringResource(R.string.status_departed)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoardDateNav(
    date: LocalDate,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, dd MMM", locale) }
    val today = RailwayClock.today()
    val isRelative = date == today || date == today.minusDays(1) || date == today.plusDays(1)
    val label = when (date) {
        today -> stringResource(R.string.board_date_today)
        today.minusDays(1) -> stringResource(R.string.board_date_yesterday)
        today.plusDays(1) -> stringResource(R.string.board_date_tomorrow)
        else -> date.format(formatter)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.board_prev_day_cd))
        }
        Surface(
            onClick = onPick,
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (isRelative) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        date.format(formatter),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onNext) {
            Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.board_next_day_cd))
        }
    }
}

@Composable
private fun PeriodAndTimeFilters(
    showPeriod: Boolean,
    period: BoardPeriod,
    onPeriod: (BoardPeriod) -> Unit,
    timeOfDay: TimeOfDay,
    onTimeOfDay: (TimeOfDay) -> Unit,
    sortByActual: Boolean,
    onSortChange: (Boolean) -> Unit
) {
    var timeMenuExpanded by remember { mutableStateOf(false) }
    val timeLabel = if (timeOfDay == TimeOfDay.ALL_DAY) {
        stringResource(R.string.board_time_all_day)
    } else {
        String.format(LocalConfiguration.current.locales[0], "%02d–%02d", timeOfDay.startHour, timeOfDay.endHour)
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = com.portalpasazera.ui.components.Grid.edge),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            SortModeSelector(sortByActual = sortByActual, onSelect = onSortChange)
        }
        item {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }
        if (showPeriod) {
            items(listOf(BoardPeriod.PAST, BoardPeriod.NOW, BoardPeriod.FUTURE, BoardPeriod.ALL)) { p ->
                val label = when (p) {
                    BoardPeriod.PAST -> stringResource(R.string.board_period_past)
                    BoardPeriod.NOW -> stringResource(R.string.board_period_now)
                    BoardPeriod.FUTURE -> stringResource(R.string.board_period_future)
                    BoardPeriod.ALL -> stringResource(R.string.board_period_all)
                }
                PortalFilterChip(
                    label = label,
                    selected = period == p,
                    onClick = { onPeriod(p) }
                )
            }
        }
        item {
            Box {
                PortalFilterChip(
                    label = timeLabel,
                    selected = timeOfDay != TimeOfDay.ALL_DAY,
                    onClick = { timeMenuExpanded = true }
                )
                DropdownMenu(
                    expanded = timeMenuExpanded,
                    onDismissRequest = { timeMenuExpanded = false }
                ) {
                    TimeOfDay.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (option == TimeOfDay.ALL_DAY) {
                                        stringResource(R.string.board_time_all_day)
                                    } else {
                                        String.format(LocalConfiguration.current.locales[0], "%02d:00–%02d:00", option.startHour, option.endHour)
                                    }
                                )
                            },
                            onClick = {
                                onTimeOfDay(option)
                                timeMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val borderColor by animateColorAsState(
        if (selected) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant,
        animationSpec = PortalMotion.fastColorSpec,
        label = "filterChipBorderColor"
    )
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        modifier = modifier.clip(RoundedCornerShape(999.dp)).portalHaze(LocalHazeState.current, tint = scheme.surface),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.8.dp, borderColor),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = scheme.onSurfaceVariant,
            selectedContainerColor = scheme.primary.copy(alpha = 0.16f),
            selectedLabelColor = scheme.onPrimaryContainer
        )
    )
}

@Composable
private fun SortModeSelector(sortByActual: Boolean, onSelect: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(modifier = Modifier.padding(2.dp)) {
            SortSegment(
                label = stringResource(R.string.board_sort_actual),
                selected = sortByActual,
                onClick = { onSelect(true) }
            )
            SortSegment(
                label = stringResource(R.string.board_sort_schedule),
                selected = !sortByActual,
                onClick = { onSelect(false) }
            )
        }
    }
}

@Composable
private fun SortSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f) else Color.Transparent,
        animationSpec = PortalMotion.fastColorSpec,
        label = "sortSegmentBackground"
    )
    val foreground by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = PortalMotion.fastColorSpec,
        label = "sortSegmentForeground"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = foreground
        )
    }
}

