package com.portalpasazera.ui.screens

import com.portalpasazera.ui.components.PortalCard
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.portalpasazera.R
import com.portalpasazera.data.Station
import com.portalpasazera.ui.AppViewModel
import com.portalpasazera.ui.components.AlertBanner
import com.portalpasazera.ui.components.EmptyState
import com.portalpasazera.ui.theme.PortalTheme

@Composable
fun FavoritesScreen(
    viewModel: AppViewModel,
    onRouteClick: () -> Unit,
    onStationClick: (Station) -> Unit
) {
    val favoriteIds by viewModel.favoriteStationIds.collectAsStateWithLifecycle()
    val homeId by viewModel.homeStationId.collectAsStateWithLifecycle()
    val routes by viewModel.favoriteRoutes.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val stations = favoriteIds.map { viewModel.stationById(it) }
    val home = viewModel.stationById(homeId)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text(stringResource(R.string.saved_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.saved_headline), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.saved_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            HomeStationCard(
                station = home,
                onClick = { onStationClick(home) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        item {
            Spacer(Modifier.height(20.dp))
            SectionTitle(title = stringResource(R.string.saved_favorite_stations), modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(10.dp))
        }

        if (stations.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.saved_no_stations_title),
                    message = stringResource(R.string.saved_no_stations_message)
                )
            }
        } else {
            items(stations, key = { it.id }) { station ->
                Box(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    FavoriteStationRow(
                        station = station,
                        isHome = station.id == homeId,
                        onClick = { onStationClick(station) },
                        onSetHome = { viewModel.setHomeStation(station.id) },
                        onRemove = { viewModel.toggleFavoriteStation(station.id) }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            SectionTitle(title = stringResource(R.string.saved_routes), modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(10.dp))
        }

        if (routes.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.saved_no_routes_title),
                    message = stringResource(R.string.saved_no_routes_message)
                )
            }
        } else {
            items(routes, key = { it.id }) { route ->
                Box(Modifier.padding(horizontal = 20.dp, vertical = 5.dp)) {
                    SavedRouteRow(
                        label = route.label,
                        subtitle = "${route.origin.name} → ${route.destination.name}",
                        onClick = {
                            viewModel.useFavoriteRoute(route)
                            onRouteClick()
                        },
                        onRemove = { viewModel.toggleFavoriteRoute(route.origin, route.destination) }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionTitle(title = stringResource(R.string.saved_smart_alerts))
                if (alerts.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearAlerts() }) { Text(stringResource(R.string.common_clear)) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (alerts.isEmpty()) {
            item {
                Box(Modifier.padding(horizontal = 20.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = PortalTheme.status.onTime)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.saved_no_alerts_message),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(alerts, key = { it.id }) { alert ->
                Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    AlertBanner(alert = alert, onDismiss = { viewModel.dismissAlert(alert.id) })
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeStationCard(station: Station, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PortalCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tint = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.saved_home_station), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(2.dp))
                Text(station.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(station.city, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoriteStationRow(
    station: Station,
    isHome: Boolean,
    onClick: () -> Unit,
    onSetHome: () -> Unit,
    onRemove: () -> Unit
) {
    PortalCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(station.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    if (isHome) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(stringResource(R.string.saved_home_badge), modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
                Text(station.city, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onSetHome) {
                Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.saved_set_home_cd), tint = if (isHome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.saved_remove_cd), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedRouteRow(
    label: String,
    subtitle: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    PortalCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.saved_remove_cd), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
