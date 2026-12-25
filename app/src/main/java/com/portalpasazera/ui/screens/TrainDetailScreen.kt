package com.portalpasazera.ui.screens

import com.portalpasazera.ui.components.tabular
import com.portalpasazera.ui.components.PortalCard
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.DirectionsRailway
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.portalpasazera.R
import com.portalpasazera.data.BoardNote
import com.portalpasazera.data.BoardValue
import com.portalpasazera.data.RarityTier
import com.portalpasazera.data.RouteStatus
import com.portalpasazera.data.ServiceFrequency
import com.portalpasazera.data.ServiceStatus
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.data.TrainTitleFormatter
import com.portalpasazera.data.Stop
import com.portalpasazera.data.StopState
import com.portalpasazera.data.computeStopStates
import com.portalpasazera.data.TrainRarity
import com.portalpasazera.data.TrainRarityCatalog
import com.portalpasazera.data.TrainService
import com.portalpasazera.ui.AppViewModel
import com.portalpasazera.ui.components.DataSourceBadge
import com.portalpasazera.ui.components.PlatformBadge
import com.portalpasazera.ui.components.platformTrackLabel
import com.portalpasazera.ui.components.RarityBadge
import com.portalpasazera.ui.components.StopMapSheet
import com.portalpasazera.ui.components.StatusPill
import com.portalpasazera.ui.components.TrainCategoryBadge
import com.portalpasazera.ui.components.fmt
import com.portalpasazera.ui.theme.PortalTheme
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainDetailScreen(
    trainId: String,
    viewModel: AppViewModel,
    settings: SettingsRepository,
    onBack: () -> Unit
) {
    val selected by viewModel.selectedTrain.collectAsStateWithLifecycle()
    val tracked by viewModel.trackedTrips.collectAsStateWithLifecycle()
    val trackingAction = com.portalpasazera.ui.components.rememberTrackingAction(viewModel)
    val context = androidx.compose.ui.platform.LocalContext.current
    val nameFirst by settings.nameFirst.collectAsStateWithLifecycle()
    LaunchedEffect(trainId) {
        if (selected?.id != trainId) viewModel.selectTrainById(trainId)
        viewModel.enrichSelectedTrain()
    }
    val train = selected?.takeIf { it.id == trainId }
    var showStopMap by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = if (PortalTheme.isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.train_details_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    if (train != null) {
                        val isTracked = tracked.any { it.id == train.id && it.date == (train.serviceDate ?: com.portalpasazera.data.RailwayClock.today()) }
                        IconButton(onClick = { trackingAction(train) }) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.Notifications,
                                contentDescription = stringResource(if (isTracked) R.string.stop_tracking else R.string.track_trip),
                                tint = if (isTracked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val scheduledLabel = stringResource(R.string.share_scheduled)
                        val actualLabel = stringResource(R.string.share_actual)
                        val platformLabel = stringResource(R.string.share_platform)
                        val delayLabel = stringResource(R.string.share_delay)
                        val unknown = stringResource(R.string.delay_reason_unknown)
                        IconButton(onClick = {
                            val text = buildString {
                                appendLine(train.title + (train.name?.let { " · $it" } ?: ""))
                                appendLine("${train.origin.name} → ${train.destination.name}")
                                appendLine(train.carrier.name)
                                appendLine("$actualLabel: ${train.actualTime.fmt()}")
                                appendLine("$scheduledLabel: ${train.scheduledTime.fmt()}")
                                appendLine("$platformLabel: ${train.platform.ifBlank { "—" }}")
                                if (train.delayMinutes > 0) {
                                    appendLine("$delayLabel: +${train.delayMinutes} min")
                                    append(train.delayReason?.takeIf { it.isNotBlank() } ?: unknown)
                                }
                            }.trim()
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                                .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                            context.startActivity(android.content.Intent.createChooser(send, null))
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share_trip))
                        }
                    }
                },
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (PortalTheme.isGlass) Color.Transparent else MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        if (train == null) {
            Box(Modifier
                .fillMaxSize()
                .padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.train_loading))
            }
            return@Scaffold
        }

        val stopStates = computeStopStates(train.stops, train.status, train.serviceDate)
        val rarity = TrainRarityCatalog.resolve(train)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = com.portalpasazera.ui.components.Grid.listEnd)
        ) {
            item {
                androidx.compose.foundation.layout.Column(Modifier.padding(horizontal=16.dp)) { TrainStudio(train) }
                TrainHero(train = train, nameFirst = nameFirst, modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge, vertical = 8.dp))
            }
            item {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { showStopMap = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = com.portalpasazera.ui.components.Grid.edge),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.List, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.stop_map_title))
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                LivePositionCard(train = train, states = stopStates, modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge))
            }
            if (rarity != null) {
                item {
                    Spacer(Modifier.height(12.dp))
                    RarityCard(rarity = rarity.rarity, modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge))
                }
            }
            item {
                Spacer(Modifier.height(20.dp))
                Text(
                    stringResource(R.string.train_route_timeline),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.train_route_timeline_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge)
                )
                Spacer(Modifier.height(12.dp))
            }

            itemsIndexed(train.stops) { index, stop ->
                StopRow(
                    stop = stop,
                    index = index,
                    lastIndex = train.stops.lastIndex,
                    state = stopStates.getOrElse(index) { StopState.PLANNED },
                    delayMinutes = train.delayMinutes,
                    status = train.status,
                    modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge)
                )
            }

            item {
                Spacer(Modifier.height(16.dp))
                InfoCard(train = train, modifier = Modifier.padding(horizontal = com.portalpasazera.ui.components.Grid.edge))
            }
        }
    }

    if (showStopMap && train != null) {
        StopMapSheet(train = train, onDismiss = { showStopMap = false })
    }
}

@Composable
internal fun TrainHero(train: TrainService, nameFirst: Boolean, modifier: Modifier = Modifier) {
    PortalCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrainCategoryBadge(train.category)
                Spacer(Modifier.width(10.dp))
                Text(
                    TrainTitleFormatter.format(train.number, train.name, nameFirst),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "${train.origin.name} → ${train.destination.name}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = train.carrier.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                DataSourceBadge(status = train.dataSource)
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TimeBlock(
                        label = stringResource(R.string.train_departure),
                        scheduled = train.scheduledTime,
                        actual = train.actualTime,
                        status = train.status,
                        delayMinutes = train.delayMinutes
                    )
                    val lastArr = train.stops.lastOrNull()?.actualArrival ?: train.stops.lastOrNull()?.scheduledArrival
                    val lastSched = train.stops.lastOrNull()?.scheduledArrival
                    if (lastArr != null && lastSched != null) {
                        TimeBlock(
                            label = stringResource(R.string.train_arrival),
                            scheduled = lastSched,
                            actual = lastArr,
                            status = train.status,
                            delayMinutes = train.delayMinutes
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    StatusPill(status = train.status, delayMinutes = train.delayMinutes)
                    Spacer(Modifier.height(8.dp))
                    PlatformBadge(platform = train.platform, changed = train.platformChanged)
                }
            }
            if (train.delayMinutes > 0) {
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.delay_reason_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    train.delayReason?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.delay_reason_unknown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PortalTheme.status.delay
                )
            }
        }
    }
}

@Composable
private fun TimeBlock(
    label: String,
    scheduled: LocalTime,
    actual: LocalTime,
    status: ServiceStatus,
    delayMinutes: Int
) {
    val s = PortalTheme.status
    val color = when (status) {
        ServiceStatus.DELAYED -> s.delay
        ServiceStatus.CANCELLED -> s.cancelled
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(actual.fmt(), style = MaterialTheme.typography.titleLarge.tabular(), fontWeight = FontWeight.Bold, color = color)
        if (delayMinutes > 0 || status == ServiceStatus.CANCELLED) {
            Text(
                scheduled.fmt(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough
            )
        }
    }
}

@Composable
private fun LivePositionCard(train: TrainService, states: List<StopState>, modifier: Modifier = Modifier) {
    val s = PortalTheme.status
    val stops = train.stops
    val passedCount = states.count { it == StopState.PASSED }
    val progress = if (stops.size <= 1) 1f else (passedCount.toFloat() / stops.lastIndex).coerceIn(0f, 1f)
    val currentIndex = states.indexOfFirst { it == StopState.CURRENT }
    val nextIndex = states.indexOfFirst { it == StopState.NEXT }
    val positionLabel = when {
        train.status == ServiceStatus.CANCELLED -> stringResource(R.string.train_position_cancelled)
        currentIndex >= 0 -> stringResource(R.string.train_position_at, stops.getOrNull(currentIndex)?.station?.city ?: "")
        nextIndex == 0 -> stringResource(R.string.train_position_waiting, stops.firstOrNull()?.station?.city ?: train.origin.city)
        nextIndex > 0 -> stringResource(
            R.string.train_position_between,
            stops.getOrNull(nextIndex - 1)?.station?.city ?: "",
            stops.getOrNull(nextIndex)?.station?.city ?: ""
        )
        else -> stringResource(R.string.train_position_arrived, train.destination.city)
    }

    PortalCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        tint = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.DirectionsRailway,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.map_schedule_estimate), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            Text(positionLabel, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            // Progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (train.status == ServiceStatus.CANCELLED) s.cancelled else MaterialTheme.colorScheme.primary)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(train.origin.city, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(R.string.train_route_progress, (progress * 100).toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(train.destination.city, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RarityCard(rarity: TrainRarity, modifier: Modifier = Modifier) {
    val rarityColor = rarityColor(rarity.tier)
    val routeColor = when (rarity.routeStatus) {
        RouteStatus.STABLE -> PortalTheme.status.onTime
        RouteStatus.AT_RISK -> PortalTheme.status.delay
        RouteStatus.SEASONAL -> PortalTheme.status.boarding
    }
    val boardColor = boardValueColor(rarity.boardValue)

    PortalCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = rarityColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.rarity_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.width(8.dp))
                RarityBadge(tier = rarity.tier)
            }
            Spacer(Modifier.height(14.dp))
            RarityInfoRow(
                icon = Icons.Rounded.AccessTime,
                label = stringResource(R.string.rarity_frequency_label),
                value = frequencyText(rarity.frequency),
                valueColor = rarityColor
            )
            Spacer(Modifier.height(12.dp))
            RarityInfoRow(
                icon = Icons.Rounded.DirectionsRailway,
                label = stringResource(R.string.rarity_route_status_label),
                value = routeStatusText(rarity.routeStatus),
                valueColor = routeColor
            )
            Spacer(Modifier.height(12.dp))
            RarityInfoRow(
                icon = Icons.Rounded.Star,
                label = stringResource(R.string.rarity_board_value_label),
                value = boardValueText(rarity.boardValue),
                valueColor = boardColor
            )
            Spacer(Modifier.height(6.dp))
            BoardValueIndicator(value = rarity.boardValue, color = boardColor)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(boardNoteText(rarity.boardNote)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RarityInfoRow(icon: ImageVector, label: String, value: String, valueColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = valueColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = valueColor)
        }
    }
}

@Composable
private fun BoardValueIndicator(value: BoardValue, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (index <= value.ordinal) color else MaterialTheme.colorScheme.surfaceVariant
                    )
            )
        }
    }
}

@Composable
private fun rarityColor(tier: RarityTier): Color {
    val c = PortalTheme.rarity
    return when (tier) {
        RarityTier.COMMON -> c.common
        RarityTier.UNCOMMON -> c.uncommon
        RarityTier.RARE -> c.rare
        RarityTier.LEGENDARY -> c.legendary
    }
}

@Composable
private fun boardValueColor(value: BoardValue): Color {
    val c = PortalTheme.rarity
    return when (value) {
        BoardValue.LOW -> c.common
        BoardValue.MEDIUM -> c.uncommon
        BoardValue.HIGH -> c.rare
        BoardValue.VERY_HIGH -> c.legendary
    }
}

@Composable
private fun frequencyText(frequency: ServiceFrequency): String = when (frequency) {
    ServiceFrequency.DAILY -> stringResource(R.string.rarity_frequency_daily)
    ServiceFrequency.LIMITED -> stringResource(R.string.rarity_frequency_limited)
    ServiceFrequency.RARE_RUNS -> stringResource(R.string.rarity_frequency_rare)
    ServiceFrequency.ENDANGERED -> stringResource(R.string.rarity_frequency_endangered)
}

@Composable
private fun routeStatusText(status: RouteStatus): String = when (status) {
    RouteStatus.STABLE -> stringResource(R.string.rarity_route_stable)
    RouteStatus.AT_RISK -> stringResource(R.string.rarity_route_at_risk)
    RouteStatus.SEASONAL -> stringResource(R.string.rarity_route_seasonal)
}

@Composable
private fun boardValueText(value: BoardValue): String = when (value) {
    BoardValue.LOW -> stringResource(R.string.rarity_board_value_low)
    BoardValue.MEDIUM -> stringResource(R.string.rarity_board_value_medium)
    BoardValue.HIGH -> stringResource(R.string.rarity_board_value_high)
    BoardValue.VERY_HIGH -> stringResource(R.string.rarity_board_value_very_high)
}

private fun boardNoteText(note: BoardNote): Int = when (note) {
    BoardNote.MODERN_SCREENS -> R.string.rarity_board_note_modern
    BoardNote.MIXED_DISPLAY -> R.string.rarity_board_note_mixed
    BoardNote.CLASSIC_PLASTIC -> R.string.rarity_board_note_classic
    BoardNote.LEGENDARY_PLASTIC -> R.string.rarity_board_note_legendary
}

@Composable
internal fun StopRow(
    stop: Stop,
    index: Int,
    lastIndex: Int,
    state: StopState,
    delayMinutes: Int,
    status: ServiceStatus,
    modifier: Modifier = Modifier
) {
    val s = PortalTheme.status
    val isPast = state == StopState.PASSED
    val isCurrent = state == StopState.CURRENT
    val isNext = state == StopState.NEXT
    val isLast = index == lastIndex
    val dotColor = when {
        status == ServiceStatus.CANCELLED -> s.cancelled
        isCurrent || isNext -> MaterialTheme.colorScheme.primary
        isPast -> s.onTime
        else -> MaterialTheme.colorScheme.outline
    }
    val lineColor = if (isPast) s.onTime.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val textAlpha = if (isPast) 0.7f else 1f

    Row(modifier = modifier.fillMaxWidth()) {
        // Timeline column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(28.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isCurrent) 14.dp else 10.dp)
                    .clip(CircleShape)
                    .background(if (isPast || isCurrent || isNext) dotColor else Color.Transparent)
                    .then(if (!isPast && !isCurrent && !isNext) Modifier.border(1.5.dp, dotColor, CircleShape) else Modifier)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(64.dp)
                        .background(lineColor)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 20.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stop.station.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrent) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                stringResource(R.string.train_now),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                val arrText = stop.actualArrival?.fmt() ?: stop.scheduledArrival?.fmt() ?: "—"
                val depText = stop.actualDeparture?.fmt() ?: stop.scheduledDeparture?.fmt() ?: "—"
                val schedArr = stop.scheduledArrival?.fmt()
                val schedDep = stop.scheduledDeparture?.fmt()
                val baseTime = when {
                    index == 0 -> stringResource(R.string.train_dep, depText)
                    index == lastIndex -> stringResource(R.string.train_arr, arrText)
                    else -> stringResource(R.string.train_arr_dep, arrText, depText)
                }
                val schedSuffix = when {
                    delayMinutes <= 0 -> ""
                    index == 0 && schedDep != null -> " " + stringResource(R.string.train_sched, schedDep)
                    index == lastIndex && schedArr != null -> " " + stringResource(R.string.train_sched, schedArr)
                    else -> ""
                }
                val hasTimes = stop.actualArrival != null || stop.scheduledArrival != null ||
                    stop.actualDeparture != null || stop.scheduledDeparture != null
                if (hasTimes) {
                    Text(
                        baseTime + schedSuffix,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = when {
                            delayMinutes > 0 && !isPast -> s.delay
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                platformTrackLabel(stop.platform, stop.track)?.let { label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
                        textAlign = TextAlign.End
                    )
                }
                if (stop.platformChanged) {
                    Text(stringResource(R.string.platform_changed_short), style = MaterialTheme.typography.labelSmall, color = s.delay)
                }
            }
        }
    }
}

@Composable
internal fun InfoCard(train: TrainService, modifier: Modifier = Modifier) {
    PortalCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(stringResource(R.string.train_trip_info), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            InfoRow(stringResource(R.string.train_carrier), train.carrier.name)
            InfoRow(stringResource(R.string.train_category), train.category.longLabel)
            InfoRow(stringResource(R.string.train_number), "${train.category.label} ${train.number}")
            InfoRow(stringResource(R.string.train_stops), "${train.stops.size}")
            if (train.delayMinutes > 0) {
                InfoRow(
                    stringResource(R.string.train_delay),
                    stringResource(R.string.delay_plus_min, train.delayMinutes),
                    valueColor = PortalTheme.status.delay
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = valueColor)
    }
}



