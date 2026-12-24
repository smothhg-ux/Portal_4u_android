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
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainMapSheet(train: TrainService, onDismiss: () -> Unit, onDetails: () -> Unit, backdrop: ImageBitmap? = null) {
    val context = LocalContext.current
    val states = computeStopStates(train.stops, train.status, train.serviceDate)
    val next = states.indexOfFirst { it == StopState.NEXT || it == StopState.CURRENT }
    val passed = states.count { it == StopState.PASSED }
    val progress = if (states.isEmpty()) 0f else passed.toFloat() / states.size
    val haze = remember { HazeState() }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xff13191e), contentColor = Color.White) {
      Box {
        if (backdrop != null) {
            Canvas(Modifier.matchParentSize().haze(haze)) {
                drawImage(backdrop, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
            }
        }
        Box(Modifier.matchParentSize().portalHaze(if (backdrop != null) haze else null))
        CompositionLocalProvider(LocalHazeState provides if (backdrop != null) haze else null,
            androidx.compose.material3.LocalContentColor provides Color.White) {
        LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrainCategoryBadge(train.category)
                    Spacer(Modifier.width(10.dp))
                    Text(train.number, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("${train.origin.name} → ${train.destination.name}", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold)
                Text(train.carrier.name, color = muted)
                DataSourceBadge(train.dataSource)
                StatusPill(if (train.delayMinutes > 0 && train.status == ServiceStatus.ON_TIME) ServiceStatus.DELAYED else train.status, train.delayMinutes)
                if (train.delayMinutes > 0) Text(
                    train.delayReason?.takeIf { it.isNotBlank() } ?: stringResource(R.string.delay_reason_unknown),
                    color = Color(0xffffc857))
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onDetails, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.map_details)) }
                    OutlinedButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, "${train.title} · ${train.routeLabel}")
                        context.startActivity(Intent.createChooser(intent, null))
                    }) { Icon(Icons.Rounded.Share, stringResource(R.string.map_share)) }
                }
            }
            item {
                PortalCard(tint = Color(0xff13191e), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), contentColor = Color.White) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.map_country_speed), style = MaterialTheme.typography.labelSmall, color = muted)
                        Text("— / —")
                        HorizontalDivider(color = Color(0xff35404a))
                        Text(stringResource(R.string.map_next_stop), style = MaterialTheme.typography.labelSmall, color = muted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val stop = train.stops.getOrNull(next)
                                Text(stop?.station?.name ?: "—", style = MaterialTheme.typography.titleLarge)
                                Text((stop?.actualArrival ?: stop?.scheduledArrival ?: stop?.scheduledDeparture)?.fmt() ?: "—",
                                    color = muted, style = MaterialTheme.typography.bodyMedium.tabular())
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0xff39434e))) {
                            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(mint))
                        }
                        Row {
                            Text(train.origin.name, Modifier.weight(1f), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(train.destination.name, Modifier.weight(1f), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(stringResource(R.string.map_stop_count, passed, train.stops.size), color = muted)
                        Text(stringResource(R.string.map_schedule_estimate), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                }
            }
            item { Text(stringResource(R.string.train_route_timeline), style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(train.stops) { index, stop ->
                TimelineStop(stop, states[index], index == train.stops.lastIndex)
            }
            item { InfoCard(train) }
        }
        }
      }
    }
}

@Composable
private fun TimelineStop(stop: Stop, state: StopState, last: Boolean) {
    val active = state == StopState.CURRENT || state == StopState.NEXT
    val past = state == StopState.PASSED
    val time = stop.actualDeparture ?: stop.actualArrival ?: stop.scheduledDeparture ?: stop.scheduledArrival
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)
        .clip(RoundedCornerShape(12.dp))
        .background(if (active) Color(0xff1a302c) else Color.Transparent),
        verticalAlignment = Alignment.CenterVertically) {
        Text(time?.fmt() ?: "—", Modifier.width(66.dp).padding(start = 8.dp),
            style = MaterialTheme.typography.bodyMedium.tabular(), color = if (past) muted.copy(alpha = 0.7f) else Color.White)
        Box(Modifier.width(26.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            if (!last) Box(Modifier.width(2.dp).fillMaxHeight().background(Color(0xff35404a)))
            Box(Modifier.size(if (active) 14.dp else 10.dp)
                .clip(CircleShape)
                .background(if (active) mint else if (past) muted else Color(0xff151b22))
                .border(2.dp, if (active) mint else muted, CircleShape))
        }
        Text(stop.station.name, Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 14.dp),
            color = if (past) muted.copy(alpha = 0.7f) else Color.White,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
    }
}
