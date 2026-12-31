package com.portalpasazera.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsRailway
import androidx.compose.material.icons.rounded.List
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.portalpasazera.R
import com.portalpasazera.data.ServiceStatus
import com.portalpasazera.data.Stop
import com.portalpasazera.data.StopState
import com.portalpasazera.data.computeStopStates
import com.portalpasazera.data.TrainService
import com.portalpasazera.ui.theme.PortalTheme
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopMapSheet(train: TrainService, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (PortalTheme.isGlass) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        content = com.portalpasazera.ui.sheetLanguage {
            StopMapContent(train = train, onClose = onDismiss)
        }
    )
}

@Composable
private fun StopMapContent(train: TrainService, onClose: () -> Unit) {
    val states = remember(train.id) { computeStopStates(train.stops, train.status, train.serviceDate) }
    val s = PortalTheme.status
    val lineColor = when (train.status) {
        ServiceStatus.CANCELLED -> s.cancelled
        ServiceStatus.DELAYED,
        ServiceStatus.DEPARTED_DELAYED,
        ServiceStatus.ARRIVED_DELAYED -> s.delay
        else -> s.onTime
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            StopMapHeader(train = train, onClose = onClose)
        }
        if (train.stops.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.stop_map_empty),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            itemsIndexed(train.stops) { index, stop ->
                StopTimelineRow(
                    stop = stop,
                    index = index,
                    lastIndex = train.stops.lastIndex,
                    state = states.getOrElse(index) { StopState.PLANNED },
                    previousState = if (index > 0) states[index - 1] else null,
                    nextState = if (index < states.lastIndex) states[index + 1] else null,
                    lineColor = lineColor
                )
            }
        }
    }
}

@Composable
private fun StopMapHeader(train: TrainService, onClose: () -> Unit) {
    val travelMinutes = remember(train.id) { computeTravelMinutes(train) }
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.List, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.stop_map_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = buildString {
                        append(train.category.label)
                        append(' ')
                        append(train.number)
                        train.name?.let { append(" · ").append(it) }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_close))
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            train.carrier.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (travelMinutes > 0) {
                SummaryPill(
                    icon = Icons.Rounded.AccessTime,
                    text = stringResource(R.string.stop_map_travel_time_value, durationText(travelMinutes))
                )
            }
            SummaryPill(
                icon = Icons.Rounded.DirectionsRailway,
                text = pluralStringResource(
                    R.plurals.stop_map_stops_count,
                    train.stops.size,
                    train.stops.size
                )
            )
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SummaryPill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun StopTimelineRow(
    stop: Stop,
    index: Int,
    lastIndex: Int,
    state: StopState,
    previousState: StopState?,
    nextState: StopState?,
    lineColor: Color
) {
    val passed = state == StopState.PASSED
    val highlighted = state == StopState.CURRENT || state == StopState.NEXT
    val alpha = if (passed) 0.55f else 1f
    val s = PortalTheme.status

    val arrival = stop.actualArrival ?: stop.scheduledArrival
    val departure = stop.actualDeparture ?: stop.scheduledDeparture
    val dwellMinutes = if (arrival != null && departure != null) {
        Duration.between(arrival, departure).toMinutes().toInt()
    } else {
        0
    }
    val scheduled = stop.scheduledArrival ?: stop.scheduledDeparture
    val actual = stop.actualArrival ?: stop.actualDeparture
    val stopDelay = if (scheduled != null && actual != null) {
        Duration.between(scheduled, actual).toMinutes().toInt().coerceAtLeast(0)
    } else {
        0
    }

    val topColor = when {
        index == 0 -> Color.Transparent
        previousState == StopState.PASSED && state == StopState.PASSED -> lineColor.copy(alpha = 0.35f)
        previousState == StopState.PASSED -> lineColor
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val bottomColor = when {
        index == lastIndex -> Color.Transparent
        passed && nextState == StopState.PASSED -> lineColor.copy(alpha = 0.35f)
        passed -> lineColor
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val outlineColor = MaterialTheme.colorScheme.outline

    // Pulsing halo for the current / next stop.
    val pulse = if (highlighted) {
        val transition = rememberInfiniteTransition(label = "stop-pulse")
        val value by transition.animateFloat(
            initialValue = 0.7f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "stop-pulse-scale"
        )
        value
    } else {
        1f
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .width(50.dp)
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (arrival != null) {
                Text(
                    arrival.fmt(),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                    textAlign = TextAlign.End
                )
            }
            if (departure != null) {
                Text(
                    departure.fmt(),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    textAlign = TextAlign.End
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .drawBehind {
                    val x = 15.dp.toPx()
                    val dotY = 20.dp.toPx()
                    val stroke = 1.5.dp.toPx()
                    drawLine(topColor, Offset(x, 0f), Offset(x, dotY), strokeWidth = stroke)
                    drawLine(bottomColor, Offset(x, dotY), Offset(x, size.height), strokeWidth = stroke)
                    val radius = if (highlighted) 6.dp.toPx() else 4.5f.dp.toPx()
                    if (highlighted) {
                        drawCircle(lineColor.copy(alpha = 0.25f), radius = radius * 1.9f * pulse, center = Offset(x, dotY))
                        drawCircle(lineColor, radius = radius, center = Offset(x, dotY))
                    } else if (state == StopState.PASSED) {
                        drawCircle(lineColor.copy(alpha = 0.4f), radius = radius, center = Offset(x, dotY))
                    } else {
                        drawCircle(surfaceColor, radius = radius, center = Offset(x, dotY))
                        drawCircle(outlineColor, radius = radius, center = Offset(x, dotY), style = Stroke(width = stroke))
                    }
                }
                .padding(start = 34.dp, top = 8.dp, bottom = 16.dp, end = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stop.station.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                StopStateChip(state = state)
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                platformTrackLabel(stop.platform, stop.track)?.let { InfoTag(it) }
                if (dwellMinutes > 1) {
                    InfoTag(stringResource(R.string.stop_dwell, dwellMinutes))
                }
                if (stopDelay > 0) {
                    InfoTag(stringResource(R.string.delay_plus_min, stopDelay), tint = s.delay)
                }
            }
        }
    }
}

@Composable
private fun StopStateChip(state: StopState) {
    val label = when (state) {
        StopState.PASSED -> stringResource(R.string.stop_state_passed)
        StopState.CURRENT -> stringResource(R.string.stop_state_current)
        StopState.NEXT -> stringResource(R.string.stop_state_next)
        StopState.PLANNED -> stringResource(R.string.stop_state_planned)
    }
    val (fg, bg) = when (state) {
        StopState.PASSED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
        StopState.CURRENT -> MaterialTheme.colorScheme.onPrimary to MaterialTheme.colorScheme.primary
        StopState.NEXT -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        StopState.PLANNED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun InfoTag(text: String, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

private fun computeTravelMinutes(train: TrainService): Int {
    val stops = train.stops
    if (stops.isEmpty()) return 0
    val firstDeparture = stops.first().actualDeparture ?: stops.first().scheduledDeparture
        ?: stops.first().actualArrival ?: stops.first().scheduledArrival
    val lastArrival = stops.last().actualArrival ?: stops.last().scheduledArrival
        ?: stops.last().actualDeparture ?: stops.last().scheduledDeparture
    if (firstDeparture == null || lastArrival == null) return 0
    var minutes = Duration.between(firstDeparture, lastArrival).toMinutes().toInt()
    if (minutes < 0) minutes += 24 * 60 // overnight service
    return minutes.coerceAtLeast(0)
}
