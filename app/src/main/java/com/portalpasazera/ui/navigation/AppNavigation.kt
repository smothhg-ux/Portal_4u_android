package com.portalpasazera.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsRailway
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.portalpasazera.R
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.ui.AppViewModel
import com.portalpasazera.ui.components.GlassEffects
import com.portalpasazera.ui.components.refractedGlass
import com.portalpasazera.ui.components.glassRim
import com.portalpasazera.ui.components.LocalHazeState
import com.portalpasazera.ui.components.portalHaze
import androidx.compose.ui.text.style.TextOverflow
import com.portalpasazera.ui.screens.BoardScreen
import com.portalpasazera.ui.screens.FavoritesScreen
import com.portalpasazera.ui.screens.PlannerScreen
import com.portalpasazera.ui.screens.SettingsScreen
import com.portalpasazera.ui.screens.TrainDetailScreen
import com.portalpasazera.ui.theme.PortalTheme
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

sealed class Dest(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    data object Board : Dest("board", R.string.nav_board, Icons.Rounded.DirectionsRailway)
    data object LiveMap : Dest("live-map", R.string.nav_live_map, Icons.Rounded.Map)
    data object Planner : Dest("planner", R.string.nav_planner, Icons.Rounded.Route)
    data object Favorites : Dest("favorites", R.string.nav_saved, Icons.Rounded.Favorite)
    data object Settings : Dest("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

private val bottomTabs = listOf(Dest.Board, Dest.LiveMap, Dest.Planner, Dest.Favorites, Dest.Settings)

@Composable
fun PortalApp(viewModel: AppViewModel, settings: SettingsRepository, widgetTripId: String? = null) {
    val navController = rememberNavController()
    androidx.compose.runtime.LaunchedEffect(widgetTripId) {
        if (widgetTripId != null && viewModel.openWidgetTrip(widgetTripId)) {
            navController.navigate("train/${android.net.Uri.encode(widgetTripId)}")
        }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = bottomTabs.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    Scaffold(
        containerColor = if (PortalTheme.isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                if (PortalTheme.isGlass) {
                    FloatingGlassDock(navController = navController, currentDestination = currentDestination)
                } else {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        NavBarItems(navController = navController, currentDestination = currentDestination)
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Dest.Board.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(220)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(220)) },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(220)) }
        ) {
            composable(Dest.Board.route) {
                BoardScreen(
                    viewModel = viewModel,
                    settings = settings,
                    onTrainClick = { trainId ->
                        viewModel.selectTrainById(trainId)
                        navController.navigate("train/$trainId")
                    }
                )
            }
            composable(Dest.LiveMap.route) {
                com.portalpasazera.ui.screens.LiveMapScreen(viewModel) { trainId ->
                    viewModel.selectTrainById(trainId)
                    navController.navigate("train/$trainId")
                }
            }
            composable(Dest.Planner.route) {
                PlannerScreen(
                    viewModel = viewModel,
                    onTrainClick = { trainId ->
                        viewModel.selectTrainById(trainId)
                        navController.navigate("train/$trainId")
                    }
                )
            }
            composable(Dest.Favorites.route) {
                FavoritesScreen(
                    viewModel = viewModel,
                    onRouteClick = {
                        navController.navigate(Dest.Planner.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onStationClick = { station ->
                        viewModel.selectStation(station)
                        navController.navigate(Dest.Board.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(Dest.Settings.route) {
                SettingsScreen(settings = settings)
            }
            composable(
                route = "train/{trainId}",
                arguments = listOf(navArgument("trainId") { type = NavType.StringType })
            ) { backStackEntry ->
                val trainId = backStackEntry.arguments?.getString("trainId") ?: return@composable
                TrainDetailScreen(
                    trainId = trainId,
                    viewModel = viewModel,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

/**
 * Floating pill dock: a compact, blurred glass bar inset from the screen edges.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
private fun FloatingGlassDock(navController: NavController, currentDestination: NavDestination?) {
    val scheme = MaterialTheme.colorScheme
    val dark = PortalTheme.isDark
    val hazeState = LocalHazeState.current
    val shape = RoundedCornerShape(999.dp)
    val specular = if (dark) {
        // Thin light edge, exactly 0.08 as in the design spec.
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.04f)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF182028).copy(alpha = 0.10f), Color(0xFF182028).copy(alpha = 0.04f)))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Box(Modifier.fillMaxWidth().clip(shape)) {
            Box(Modifier.matchParentSize().portalHaze(hazeState, 26.dp, if (dark) Color(0xFF13191E) else Color.White)
                .border(0.5.dp, specular, shape))
            NavigationBar(
                modifier = Modifier.fillMaxWidth().height(72.dp),
                containerColor = Color.Transparent,
                contentColor = scheme.onSurfaceVariant,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                NavBarItems(navController = navController, currentDestination = currentDestination)
            }
        }
    }
}
@Composable
private fun RowScope.NavBarItems(navController: NavController, currentDestination: NavDestination?) {
    bottomTabs.forEach { tab ->
        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
        val dark = PortalTheme.isDark
        val iconScale by animateFloatAsState(if (selected) 1.08f else 1f, tween(180), label = "tabScale")
        val activeColor = MaterialTheme.colorScheme.primary
        val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
        Column(
            modifier = Modifier.weight(1f).height(64.dp).selectable(
                selected = selected, role = Role.Tab, onClick = {
                navController.navigate(tab.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
                },
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
        ) {
            Box(
                Modifier.size(44.dp, 28.dp).background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent,
                    RoundedCornerShape(999.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(tab.icon, contentDescription = null,
                    tint = if (selected) activeColor else inactiveColor,
                    modifier = Modifier.size(23.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale })
            }
            Spacer(Modifier.height(3.dp))
            Text(stringResource(tab.labelRes), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                fontSize = 11.sp, letterSpacing = 0.sp, color = if (selected) activeColor else inactiveColor)
        }
    }
}





