package com.portalpasazera.ui.screens

import com.portalpasazera.data.RailwayClock
import com.portalpasazera.ui.components.tabular
import com.portalpasazera.ui.components.PortalCard
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.portalpasazera.R
import com.portalpasazera.data.RouteConnection
import com.portalpasazera.data.ServiceStatus
import com.portalpasazera.data.Station
import com.portalpasazera.ui.AppViewModel
import com.portalpasazera.ui.PlannerField
import com.portalpasazera.ui.components.EmptyState
import com.portalpasazera.ui.components.StatusPill
import com.portalpasazera.ui.components.TrainCategoryBadge
import com.portalpasazera.ui.components.durationText
import com.portalpasazera.ui.components.fmt
import com.portalpasazera.ui.theme.PortalTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    viewModel: AppViewModel,
    onTrainClick: (String) -> Unit
) {
    val state by viewModel.planner.collectAsStateWithLifecycle()
    val favoriteRoutes by viewModel.favoriteRoutes.collectAsStateWithLifecycle()
    var showTimePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val appLocale = LocalConfiguration.current.locales[0]
    val dateFormatter = remember(appLocale) { DateTimeFormatter.ofPattern("EEE, dd MMM", appLocale) }
    val shortDateFormatter = remember(appLocale) { DateTimeFormatter.ofPattern("dd MMM", appLocale) }

    if (showTimePicker) {
        val tpState = rememberTimePickerState(
            initialHour = state.time.hour,
            initialMinute = state.time.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setPlannerTime(tpState.hour, tpState.minute)
                    showTimePicker = false
                }) { Text(stringResource(R.string.common_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.common_cancel)) }
            },
            title = { Text(stringResource(R.string.planner_departure_time)) },
            text = { TimePicker(state = tpState) }
        )
    }

    if (showDatePicker) {
        val picker = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = state.date.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let {
                        viewModel.setPlannerDate(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.common_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        ) { androidx.compose.material3.DatePicker(state = picker) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text(stringResource(R.string.planner_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.planner_headline), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.planner_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            PortalCard(
                modifier = Modifier.padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    PlannerFieldInput(
                        label = stringResource(R.string.planner_from),
                        value = state.originQuery,
                        onValueChange = viewModel::onPlannerOriginChange,
                        placeholder = stringResource(R.string.planner_origin_placeholder),
                        suggestions = if (state.activeField == PlannerField.ORIGIN) state.originSuggestions else emptyList(),
                        onSelect = { viewModel.selectPlannerStation(it, PlannerField.ORIGIN) },
                        onClear = { viewModel.onPlannerOriginChange("") }
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        FilledTonalIconButton(onClick = { viewModel.swapPlannerStations() }) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = stringResource(R.string.planner_swap_cd))
                        }
                    }
                    PlannerFieldInput(
                        label = stringResource(R.string.planner_to),
                        value = state.destinationQuery,
                        onValueChange = viewModel::onPlannerDestinationChange,
                        placeholder = stringResource(R.string.planner_destination_placeholder),
                        suggestions = if (state.activeField == PlannerField.DESTINATION) state.destinationSuggestions else emptyList(),
                        onSelect = { viewModel.selectPlannerStation(it, PlannerField.DESTINATION) },
                        onClear = { viewModel.onPlannerDestinationChange("") }
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PickerChip(
                            label = state.date.format(dateFormatter),
                            icon = { Icon(Icons.Rounded.CalendarMonth, null, modifier = Modifier.size(18.dp)) },
                            onClick = { showDatePicker = true },
                            modifier = Modifier.weight(1f)
                        )
                        PickerChip(
                            label = state.time.fmt(),
                            icon = { Icon(Icons.Rounded.AccessTime, null, modifier = Modifier.size(18.dp)) },
                            onClick = { showTimePicker = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.searchRoutes() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.planner_search))
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(stringResource(R.string.planner_connections), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (state.origin != null && state.destination != null) {
                        Text(
                            "${state.origin!!.city} → ${state.destination!!.city}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (state.origin != null && state.destination != null) {
                    val fav = favoriteRoutes.any { it.origin.id == state.origin!!.id && it.destination.id == state.destination!!.id }
                    IconButton(onClick = { viewModel.toggleFavoriteRoute(state.origin!!, state.destination!!) }) {
                        Icon(
                            if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(R.string.planner_save_route_cd),
                            tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (state.source == com.portalpasazera.data.DataSourceStatus.CACHE) {
                Text(stringResource(R.string.board_cache_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (state.isSearching) {
            item {
                Box(Modifier
                    .fillMaxWidth()
                    .padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else if (state.source == com.portalpasazera.data.DataSourceStatus.OFFLINE && state.hasSearched) {
            item { EmptyState(title = stringResource(R.string.planner_error), message = stringResource(R.string.widget_offline)) }
        } else if (state.results.isEmpty() && state.hasSearched) {
            item {
                EmptyState(
                    title = stringResource(R.string.planner_no_results_title),
                    message = stringResource(R.string.planner_no_results_message)
                )
            }
        } else {
            items(state.results, key = { it.id }) { connection ->
                Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    ConnectionCard(
                        connection = connection,
                        onLegClick = onTrainClick,
                        onClick = {
                            // open first leg's train details
                            onTrainClick(connection.legs.first().train.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlannerFieldInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    suggestions: List<Station>,
    onSelect: (Station) -> Unit,
    onClear: () -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder) },
            leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
            trailingIcon = {
                if (value.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.board_clear_cd))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )
        AnimatedVisibility(visible = suggestions.isNotEmpty()) {
            PortalCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(14.dp),
                tint = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column {
                    suggestions.take(5).forEach { station ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(station) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(station.name, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.width(6.dp))
                            Text(station.city, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerChip(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionCard(
    connection: RouteConnection,
    onLegClick: (String) -> Unit,
    onClick: () -> Unit
) {
    val s = PortalTheme.status
    val hasDelay = connection.legs.any { it.train.delayMinutes > 0 }
    val anyCancelled = connection.legs.any { it.train.status == ServiceStatus.CANCELLED }

    PortalCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        connection.departureTime.fmt(),
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "  →  ",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        connection.arrivalTime.fmt(),
                        style = MaterialTheme.typography.headlineSmall.tabular(),
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        durationText(connection.totalMinutes),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (connection.priceFromPln != null) {
                        Text(
                            stringResource(R.string.planner_price_from, connection.priceFromPln),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Legs summary
            connection.legs.forEachIndexed { index, leg ->
                Row(modifier = Modifier.fillMaxWidth().clickable { onLegClick(leg.train.id) },
                    verticalAlignment = Alignment.CenterVertically) {
                    TrainCategoryBadge(leg.train.category)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${leg.train.number} · ${leg.train.carrier.shortName}\n${leg.departureActual.fmt()} ${leg.from.city} → ${leg.arrivalActual.fmt()} ${leg.to.city}",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.platform_prefix_short, leg.departurePlatform),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (leg.platformChanged) s.delay else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (leg.platformChanged) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
                if (index < connection.legs.lastIndex) {
                    val transfer = connection.transferMinutes.getOrNull(index) ?: 0
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outline)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.planner_transfer_in, transfer, leg.to.city),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (transfer < 5) s.delay else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (transfer < 5) Text(
                        stringResource(R.string.planner_tight_transfer),
                        color = s.delay, style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val transferLabel = if (connection.isDirect) {
                        stringResource(R.string.planner_direct)
                    } else {
                        pluralStringResource(R.plurals.planner_transfers, connection.transfers, connection.transfers)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (connection.isDirect) s.onTimeBg else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            transferLabel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (connection.isDirect) s.onTime else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (hasDelay) {
                        val maxDelay = connection.legs.maxOf { it.train.delayMinutes }
                        StatusPill(status = ServiceStatus.DELAYED, delayMinutes = maxDelay)
                    } else if (anyCancelled) {
                        StatusPill(status = ServiceStatus.CANCELLED, delayMinutes = 0)
                    } else {
                        StatusPill(status = ServiceStatus.ON_TIME, delayMinutes = 0)
                    }
                }
                Text(
                    stringResource(R.string.planner_view_details),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
