package com.portalpasazera.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.Canvas
import androidx.compose.ui.unit.IntSize
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.portalpasazera.R
import com.portalpasazera.data.*
import com.portalpasazera.ui.components.*

private val mint = Color(0xff34d399)
private val muted = Color(0xff9aa7b0)

private val panel = Color(0xff1e2531)
private val rim = Color.White.copy(alpha = .1f)

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(shape)
        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(panel.copy(alpha=.84f),panel.copy(alpha=.58f)))).border(.7.dp, rim, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun RowScope.Action(icon: ImageVector, label: Int, active: Boolean = false, click: () -> Unit) {
    val color = if (active) mint else Color(0xffd0d8e6)
    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(onClick = click)
        .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(22.dp), tint = color)
        Spacer(Modifier.height(5.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall,
            color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainMapSheet(train: TrainService, tick: Long, speed: Int?, sections: List<com.portalpasazera.data.MapSegment> = emptyList(), onDismiss: () -> Unit, onDetails: () -> Unit,
                  backdrop: ImageBitmap?, tracked: Boolean, track: () -> Unit, following: Boolean,
                  follow: (() -> Unit)?, origin: androidx.compose.ui.graphics.TransformOrigin, fullRoute: Boolean = false) {
    val context = LocalContext.current
    val animate = com.portalpasazera.ui.LocalVision.current.animate
    val entrance = remember(train.id) { androidx.compose.animation.core.Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(train.id) {
        entrance.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio=.94f,stiffness=235f))
    }
    val states = remember(train, tick, sections, fullRoute) {
        if (fullRoute && sections.size + 1 == train.stops.size && train.status != ServiceStatus.CANCELLED)
            timelineStates(sections.map { it.departure to it.arrival }, java.time.Instant.ofEpochSecond(tick))
        else computeStopStates(train.stops, train.status, train.serviceDate)
    }
    val next = states.indexOfFirst { it == StopState.NEXT || it == StopState.CURRENT }
    val passed = states.count { it == StopState.PASSED }
    val mint = Color(railInk(train.id).rgb)
    val stations = train.stops
    val haze = remember { HazeState() }
    var y by remember { mutableIntStateOf(0) }
    val windowHeight = context.resources.displayMetrics.heightPixels
    ModalBottomSheet(onDismissRequest = onDismiss, modifier=Modifier.graphicsLayer {
            transformOrigin=origin
            scaleX=.94f+.06f*entrance.value
            scaleY=.94f+.06f*entrance.value
            alpha=entrance.value.coerceIn(0f,1f)
        }, containerColor = Color(0xff141922),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        scrimColor = Color.Black.copy(alpha = .06f), contentColor = Color.White, dragHandle = null,
        content = com.portalpasazera.ui.sheetLanguage {
        val sheetView = androidx.compose.ui.platform.LocalView.current
        DisposableEffect(sheetView) {
            val window = (sheetView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, sheetView) }
            val light = controller?.isAppearanceLightStatusBars
            controller?.isAppearanceLightStatusBars = false
            onDispose { if (light != null) controller?.isAppearanceLightStatusBars = light }
        }
        Box(Modifier.fillMaxWidth().fillMaxHeight(.95f).onGloballyPositioned { y = it.positionInWindow().y.toInt() }) {
            if (backdrop != null) {
                Canvas(Modifier.matchParentSize().haze(haze)) {
                    drawImage(backdrop, dstOffset = IntOffset(0, -y),
                        dstSize = IntSize(size.width.toInt(), windowHeight))
                }
                Box(Modifier.matchParentSize().portalHaze(haze, 26.dp, Color(0xff141922))
                    .background(Color(0xc0141922)))
            }
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                Column {
                    Box(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(34.dp, 4.dp).background(Color(0xffc7c7d2), CircleShape))
                    }
                    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 36.dp)) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(train.number, Modifier.weight(1f),
                                    style = MaterialTheme.typography.headlineMedium.tabular(),
                                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (!train.number.startsWith(train.category.label, true)) {
                                    Spacer(Modifier.width(8.dp))
                                    TrainCategoryBadge(train.category)
                                }
                                Spacer(Modifier.width(8.dp))
                                IconButton(onClick = onDismiss, modifier = Modifier.background(panel, CircleShape)) {
                                    Icon(Icons.Rounded.Close, stringResource(R.string.common_close), tint = muted)
                                }
                            }
                            Text(train.carrier.name, color = Color(0xffbcc5d4))
                            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DataSourceBadge(train.dataSource)
                                StatusPill(if (train.delayMinutes > 0 && train.status == ServiceStatus.ON_TIME)
                                    ServiceStatus.DELAYED else train.status, train.delayMinutes)
                            }
                            if (train.delayMinutes > 0) Text(train.delayReason?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.delay_reason_unknown), color = Color(0xffffc857))
                        }
                        item {
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(18.dp))
                                .background(panel).border(.7.dp, rim, RoundedCornerShape(18.dp)).padding(4.dp)) {
                                Action(Icons.Rounded.Route, R.string.action_route, click = onDetails)
                                Action(if (tracked) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                    R.string.action_alert, tracked, track)
                                if (follow != null) Action(Icons.Rounded.MyLocation, R.string.action_follow, following, follow)
                                Action(Icons.Rounded.Share, R.string.map_share) {
                                    val text = buildString {
                                        appendLine(train.number + " · " + train.carrier.name)
                                        appendLine("${stations.firstOrNull()?.station?.name ?: train.origin.name} → ${stations.lastOrNull()?.station?.name ?: train.destination.name}")
                                        appendLine(context.getString(R.string.share_actual) + " " + train.actualTime.fmt())
                                        appendLine(context.getString(R.string.share_scheduled) + " " + train.scheduledTime.fmt())
                                        appendLine(context.getString(R.string.share_platform) + " " + train.platform.ifBlank { "—" })
                                        if (train.delayMinutes > 0) append(context.getString(R.string.delay_plus_min, train.delayMinutes) +
                                            " · " + (train.delayReason?.takeIf { it.isNotBlank() } ?: context.getString(R.string.delay_reason_unknown)))
                                    }
                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                                        .putExtra(Intent.EXTRA_TEXT, text.trim()), null))
                                }
                            }
                        }
                        item {
                            Panel {
                                Row {
                                    val delay = if (train.delayMinutes > 0) stringResource(R.string.delay_plus_min, train.delayMinutes)
                                        else if (train.status == ServiceStatus.ON_TIME) "0" else "—"
                                    val speedText = if (speed == null) "—" else stringResource(R.string.estimated_kmh, speed)
                                    listOf(R.string.train_carrier to operatorCode(train.id), R.string.train_delay to delay,
                                        R.string.route_speed to speedText).forEachIndexed { index, (id, value) ->
                                        if (index > 0) Box(Modifier.size(1.dp, 38.dp).background(rim))
                                        Column(Modifier.weight(if (index == 2) 1.35f else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(stringResource(id).uppercase(), style = MaterialTheme.typography.labelSmall, color = muted)
                                            Text(value, color = when {
                                                index == 2 && speed != null -> mint
                                                index == 1 && train.delayMinutes > 0 -> Color(0xffffc857)
                                                else -> Color.White
                                            }, style = MaterialTheme.typography.titleSmall.tabular())
                                            if (index == 2 && speed != null) Text(stringResource(R.string.section_average),
                                                style = MaterialTheme.typography.labelSmall, color = muted,
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Panel {
                                Text(stringResource(R.string.map_next_stop), style = MaterialTheme.typography.labelSmall, color = muted)
                                val stop = stations.getOrNull(next)
                                Text(stop?.station?.name ?: "—", style = MaterialTheme.typography.titleLarge)
                                Text((stop?.actualArrival ?: stop?.actualDeparture ?: stop?.scheduledArrival ?: stop?.scheduledDeparture)?.fmt() ?: "—",
                                    color = muted, style = MaterialTheme.typography.bodyMedium.tabular())
                                Canvas(Modifier.fillMaxWidth().height(16.dp).padding(horizontal = 6.dp)) {
                                    val steps = stations.lastIndex.coerceAtLeast(1)
                                    val cursor = if (next >= 0) next else passed.coerceAtMost(steps)
                                    fun mark(i: Int) = Offset(size.width * i / steps, size.height / 2)
                                    drawLine(Color(0xff425061), mark(0), mark(steps), 3.dp.toPx())
                                    drawLine(mint, mark(0), mark(cursor), 3.dp.toPx())
                                    for (i in stations.indices) {
                                        if (i == cursor) drawCircle(mint.copy(alpha = .25f), 8.dp.toPx(), mark(i))
                                        drawCircle(if (i <= cursor) mint else muted,
                                            (if (i == cursor) 5.dp else 2.5.dp).toPx(), mark(i))
                                    }
                                }
                                Row {
                                    Text(stations.firstOrNull()?.station?.name ?: train.origin.name, Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(stations.lastOrNull()?.station?.name ?: train.destination.name, Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                HorizontalDivider(color = rim)
                                Text(stringResource(R.string.map_stop_count, passed, stations.size))
                                Text(stringResource(R.string.map_schedule_estimate), style = MaterialTheme.typography.bodySmall, color = muted)
                            }
                        }
                        item { Panel { TrainStudio(train) } }
                        if (sections.isNotEmpty()) item { Panel { SectionChart(sections, tick, mint, fullRoute, stations) } }
                        item { Text(stringResource(R.string.train_route_timeline), Modifier.padding(vertical = 14.dp),
                            style = MaterialTheme.typography.titleLarge) }
                        itemsIndexed(stations) { i, stop ->
                            TimelineStop(stop, states[i], i == 0, i == stations.lastIndex, i == next)
                        }
                        item {
                            Panel {
                                Row(Modifier.fillMaxWidth().clickable(onClick = onDetails), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.DateRange, null, tint = mint)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(R.string.map_details))
                                        Text(train.serviceDate?.toString() ?: "—", color = muted)
                                    }
                                    Icon(Icons.Rounded.ChevronRight, null, tint = muted)
                                }
                            }
                        }
                    }
                }
            }
        }
    })
}

@Composable
private fun TimelineStop(stop: Stop, state: StopState, first: Boolean, last: Boolean, active: Boolean) {
    val past = state == StopState.PASSED
    val time = stop.actualDeparture ?: stop.actualArrival ?: stop.scheduledDeparture ?: stop.scheduledArrival
    val color = if (past) Color(0xff939eaf) else Color(0xfff1f5fb)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(12.dp))
        .background(if (active) mint.copy(alpha = .1f) else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically) {
        Text(time?.fmt() ?: "—", Modifier.width(62.dp).padding(start = 6.dp),
            style = MaterialTheme.typography.bodyMedium.tabular(), color = color)
        Canvas(Modifier.width(24.dp).fillMaxHeight()) {
            val p = center
            drawLine(Color(0xff374151), if (first) p else Offset(p.x, 0f),
                if (last) p else Offset(p.x, size.height), 1.5.dp.toPx())
            if (active) drawCircle(mint.copy(alpha = .25f), 8.dp.toPx())
            drawCircle(if (active) mint else muted, (if (past) 3.dp else 5.dp).toPx())
            if (!active && !past) drawCircle(Color(0xff141922), 3.dp.toPx())
        }
        val planned = if (stop.actualDeparture != null) stop.scheduledDeparture else stop.scheduledArrival
        val actual = stop.actualDeparture ?: stop.actualArrival
        val delta = if (planned != null && actual != null)
            Math.floorMod(java.time.Duration.between(planned, actual).toMinutes().toInt() + 720, 1440) - 720 else 0
        if (delta > 0) Text("+$delta min", color = Color(0xffffc857), style = MaterialTheme.typography.labelSmall)
        Text(stop.station.name, Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 13.dp),
            color = color, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
    }
}
