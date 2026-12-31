package com.portalpasazera.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.material.icons.rounded.Radar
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.HazeState
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.PaddingValues

sealed class Dest(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    data object Board : Dest("board", R.string.nav_board, Icons.Rounded.DirectionsRailway)
    data object LiveMap : Dest("live-map", R.string.nav_live_map, Icons.Rounded.Map)
    data object Radar : Dest("radar", R.string.vision_radar, Icons.Rounded.Radar)
    data object Planner : Dest("planner", R.string.nav_planner, Icons.Rounded.Route)
    data object Favorites : Dest("favorites", R.string.nav_saved, Icons.Rounded.Favorite)
    data object Settings : Dest("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

private val bottomTabs = listOf(Dest.Board, Dest.LiveMap, Dest.Radar, Dest.Favorites, Dest.Settings, Dest.Planner)

@Composable
fun PortalApp(viewModel: AppViewModel, settings: SettingsRepository, widgetTripId: String? = null, widgetBoard: Boolean = false) {
    val navController = rememberNavController()
    val vision = com.portalpasazera.ui.LocalVision.current
    val initial = androidx.compose.runtime.saveable.rememberSaveable { if(widgetBoard || widgetTripId != null) "board" else vision.start }
    val radarPick = remember { androidx.compose.runtime.mutableStateOf<com.portalpasazera.data.MapSegment?>(null) }

    androidx.compose.runtime.LaunchedEffect(widgetTripId) {
        if (widgetTripId != null && viewModel.openWidgetTrip(widgetTripId)) {
            navController.navigate("train/${android.net.Uri.encode(widgetTripId)}")
        }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val fullMap = remember { androidx.compose.runtime.mutableStateOf(false) }
    val showBottomBar = !(fullMap.value && currentDestination?.route == Dest.LiveMap.route) && bottomTabs.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    val dockSource = remember { HazeState() }
    val overlay = showBottomBar && currentDestination?.route != Dest.Radar.route && PortalTheme.isGlass && currentDestination?.route != Dest.LiveMap.route
    val blurDock = overlay && !vision.eco && GlassEffects.canBlur()
    Scaffold(
        containerColor = if (PortalTheme.isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                FloatingGlassDock(navController, currentDestination, if (blurDock) dockSource else null)
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = initial,
            modifier = Modifier.padding(if (overlay) PaddingValues(top = innerPadding.calculateTopPadding()) else innerPadding)
                .then(if (blurDock) Modifier.haze(dockSource) else Modifier),
            enterTransition = { if (!vision.animate) androidx.compose.animation.EnterTransition.None else fadeIn(tween(220)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(320, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) { it / 7 } },
            exitTransition = { if (!vision.animate) androidx.compose.animation.ExitTransition.None else fadeOut(tween(200)) },
            popEnterTransition = { if (!vision.animate) androidx.compose.animation.EnterTransition.None else fadeIn(tween(240)) },
            popExitTransition = { if (!vision.animate) androidx.compose.animation.ExitTransition.None else fadeOut(tween(200)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(320, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) { it / 7 } }
        ) {
            composable(Dest.Board.route) {
                BoardScreen(
                    planner = { navController.navigate(Dest.Planner.route) { launchSingleTop = true } },
                    viewModel = viewModel,
                    settings = settings,
                    onTrainClick = { trainId ->
                        viewModel.selectTrainById(trainId)
                        navController.navigate("train/${android.net.Uri.encode(trainId)}")
                    }
                )
            }
            composable(Dest.Radar.route) {
                com.portalpasazera.ui.screens.RadarPanel({}, { segment ->
                    radarPick.value = segment
                    navController.navigate(Dest.LiveMap.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }, standalone=true)
            }
            composable(Dest.LiveMap.route) {
                com.portalpasazera.ui.screens.LiveMapScreen(viewModel, fullMap, radarPick, onSettings = {
                    navController.navigate(Dest.Settings.route) { launchSingleTop = true }
                }) { trainId ->
                    viewModel.selectTrainById(trainId)
                    navController.navigate("train/${android.net.Uri.encode(trainId)}")
                }
            }
            composable(Dest.Planner.route) {
                PlannerScreen(
                    viewModel = viewModel,
                    onTrainClick = { trainId ->
                        viewModel.selectTrainById(trainId)
                        navController.navigate("train/${android.net.Uri.encode(trainId)}")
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
    if(!widgetBoard && widgetTripId==null) {
        com.portalpasazera.ui.screens.ExplorerIntro()

    }
}

/**
 * Floating pill dock: a compact, blurred glass bar inset from the screen edges.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
private fun FloatingGlassDock(navController: NavController, currentDestination: NavDestination?, source: HazeState?) {
    val scheme = MaterialTheme.colorScheme
    val dark = PortalTheme.isDark
    if (!PortalTheme.isGlass) {
        NavigationBar(containerColor = scheme.surface, tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp),
            windowInsets = WindowInsets(0,0,0,0)) {
            NavBarItems(navController, currentDestination)
        }
        return
    }
    val vision = com.portalpasazera.ui.LocalVision.current
    val tabs = visibleTabs(vision.central)
    val active = tabs.indexOfFirst { it.route == currentDestination?.route }
    val weights = tabs.map { tabWeight(it) }
    val target = if (active<0) .5f else (weights.take(active).sum()+weights[active]/2)/weights.sum()
    val drag = remember { androidx.compose.runtime.mutableStateOf<Float?>(null) }
    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val center = animateFloatAsState(drag.value ?: target,
        if(vision.animate && drag.value==null) androidx.compose.animation.core.spring(.9f,310f) else androidx.compose.animation.core.snap(),
        label="Dock selection")
    val hazeState = source ?: LocalHazeState.current
    val shape = RoundedCornerShape(999.dp)
    val specular = if (dark) {
        // A single highlight along the capsule.
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.04f)))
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
            Box(Modifier.matchParentSize().refractedGlass(999.dp).portalHaze(hazeState, 15.dp, if (dark) Color(0xFF17212B) else Color.White)
                .background((if (dark) Color(0xff101720) else Color.White).copy(alpha = .28f))
                .border(0.5.dp, specular, shape))
            NavigationBar(
                modifier = Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 10.dp)
                .pointerInput(tabs,active) {
                    detectHorizontalDragGestures(
                        onDragCancel={drag.value=null},
                        onDragEnd={
                            val fraction=drag.value
                            drag.value=null
                            if(fraction!=null) {
                                val index=weights.indices.firstOrNull { weights.take(it+1).sum()>=fraction*weights.sum() } ?: tabs.lastIndex
                                if(index!=active) {
                                    feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    navController.navigate(tabs[index].route) {
                                        popUpTo(navController.graph.findStartDestination().id) {saveState=true}
                                        launchSingleTop=true
                                        restoreState=true
                                    }
                                }
                            }
                        }
                    ) { change,_ ->
                        change.consume()
                        drag.value=(change.position.x/size.width.coerceAtLeast(1)).coerceIn(.08f,.92f)
                    }
                }.drawBehind {
                    if(active<0) return@drawBehind
                    val distance = kotlin.math.abs(center.value-target)
                    val w = minOf(size.width/5.5f, 50.dp.toPx()) + 16.dp.toPx()*(distance*3).coerceAtMost(1f)
                    val h = 31.dp.toPx()
                    val x = center.value*size.width
                    val y = (size.height-h)/2 - 10.dp.toPx()
                    val start = androidx.compose.ui.geometry.Offset(x-w/2,y)
                    drawRoundRect(Brush.verticalGradient(listOf(scheme.primary.copy(.33f),scheme.primary.copy(.14f)),y,y+h),
                        start, androidx.compose.ui.geometry.Size(w,h),androidx.compose.ui.geometry.CornerRadius(h/2))
                    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(.33f),Color.Transparent),y,y+h),
                        start,androidx.compose.ui.geometry.Size(w,h),androidx.compose.ui.geometry.CornerRadius(h/2),
                        style=androidx.compose.ui.graphics.drawscope.Stroke(.65.dp.toPx()))
                },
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
private fun visibleTabs(center:String) = listOf(Dest.Board, Dest.LiveMap,
    if(center=="radar") Dest.Radar else Dest.Planner, Dest.Favorites, Dest.Settings)

private fun tabWeight(tab:Dest) = when(tab) {
    Dest.Settings -> 1.32f
    Dest.Favorites -> 1.34f
    else -> 1f
}

@Composable
private fun RowScope.NavBarItems(navController: NavController, currentDestination: NavDestination?) {
    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val center = com.portalpasazera.ui.LocalVision.current.central
    visibleTabs(center).forEach { tab ->
        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
        val dark = PortalTheme.isDark
        val iconScale by animateFloatAsState(if (selected && com.portalpasazera.ui.LocalVision.current.animate) 1.08f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 350f), label = "tabScale")
        val activeColor = MaterialTheme.colorScheme.primary
        val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
        Column(
            modifier = Modifier.weight(tabWeight(tab)).height(64.dp).selectable(
                selected = selected, role = Role.Tab, onClick = {
                if (!selected) feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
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
                Modifier.size(48.dp, 30.dp).background(
                    if (selected && !PortalTheme.isGlass) activeColor else Color.Transparent,
                    RoundedCornerShape(999.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                Icon(tab.icon, contentDescription = null,
                    tint = if (selected) if (PortalTheme.isGlass) activeColor else MaterialTheme.colorScheme.onPrimary else inactiveColor,
                    modifier = Modifier.size(23.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale })
            }
            Spacer(Modifier.height(3.dp))
            com.portalpasazera.ui.components.DockLabel(stringResource(tab.labelRes), selected)
        }
    }
}





