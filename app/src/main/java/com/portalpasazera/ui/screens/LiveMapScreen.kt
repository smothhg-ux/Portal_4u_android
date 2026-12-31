package com.portalpasazera.ui.screens

import org.maplibre.android.style.layers.CircleLayer
import androidx.compose.runtime.saveable.rememberSaveable
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import com.portalpasazera.ui.components.rememberTrackingAction
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.portalpasazera.R
import com.portalpasazera.ui.components.portalHaze
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import com.portalpasazera.data.*
import com.portalpasazera.ui.AppViewModel
import com.portalpasazera.ui.components.refractedGlass
import com.portalpasazera.ui.components.TrainCategoryBadge
import com.portalpasazera.ui.components.StatusPill
import org.maplibre.android.MapLibre
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.Style
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.camera.CameraUpdateFactory
import java.time.Instant
import kotlin.math.*

private fun cell(p: MapPoint, zoom: Double): Pair<Int, Int> {
    val scale = 256.0 * 2.0.pow(zoom) / 22.0
    val s = sin(Math.toRadians(p.lat.coerceIn(-85.0, 85.0)))
    return floor((p.lon+180)/360*scale).toInt() to
        floor((0.5-ln((1+s)/(1-s))/(4*Math.PI))*scale).toInt()
}

@Composable
fun LiveMapScreen(viewModel: AppViewModel, fullMap: MutableState<Boolean>, radarPick: MutableState<MapSegment?>, onSettings: () -> Unit, onTrainClick: (String) -> Unit) {
    val context = LocalContext.current
    var replay by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(replay) { replay=false }
    var origin by remember { mutableStateOf(androidx.compose.ui.graphics.TransformOrigin.Center) }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var radar by remember { mutableStateOf(false) }
    var company by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    androidx.activity.compose.BackHandler(fullMap.value) { fullMap.value = false }
    val touch = com.portalpasazera.ui.rememberTouch()
    val vision = com.portalpasazera.ui.LocalVision.current
    var toolsOpen by rememberSaveable { mutableStateOf(true) }
    val mapStyle = remember(context, mode) {
        if (mode == 2) satelliteStyle else {
            val file = if(mode==1) "map-light.json" else "map-dark.json"
            railStyle(context.assets.open(file).bufferedReader().use { it.readText() },mode==1)
        }
    }
    val owner = LocalLifecycleOwner.current
    var visible by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    val board by viewModel.board.collectAsStateWithLifecycle()
    val selectedTrain by viewModel.selectedTrain.collectAsStateWithLifecycle()
    val mapView = remember(context) {
        MapLibre.getInstance(context)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).also { it.onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    val station = board.selectedStation
    val hasStation = station.latitude != null && station.longitude != null
    var lat by rememberSaveable { mutableDoubleStateOf(if (hasStation) station.latitude!! else 52.1) }
    var lon by rememberSaveable { mutableDoubleStateOf(if (hasStation) station.longitude!! else 19.4) }
    var zoom by rememberSaveable { mutableDoubleStateOf(if (hasStation) 11.0 else 6.5) }
    val (locating, locate) = locationAction { fix ->
        val point = LatLng(fix.latitude, fix.longitude)
        map?.style?.getSourceAs<GeoJsonSource>("position")?.setGeoJson(
            """{"type":"Point","coordinates":[${fix.longitude},${fix.latitude}]}"""
        )
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(point, if (fix.accuracy > 1000) 11.0 else 14.0))
    }
    var ready by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf<MapViewport?>(null) }
    val cache = remember { LinkedHashMap<MapViewport, List<MapSegment>>() }
    var segments by remember { mutableStateOf<List<MapSegment>>(emptyList()) }
    var feed by remember { mutableStateOf(DataSourceStatus.NO_SOURCE) }
    var backdrop by remember { mutableStateOf<ImageBitmap?>(null) }
    val mapHaze = remember { HazeState() }
    var bounds by remember { mutableStateOf(Offset.Zero to IntSize.Zero) }
    var sheetId by remember { mutableStateOf<String?>(null) }
    val routeId = sheetId
    var following by remember { mutableStateOf(false) }
    var selectedSegment by remember { mutableStateOf<MapSegment?>(null) }
    val tracking = rememberTrackingAction(viewModel)
    val tracked by viewModel.trackedTrips.collectAsStateWithLifecycle()
    var trackedOnly by remember { mutableStateOf(false) }
    var routePaths by remember { mutableStateOf<List<List<MapPoint>>>(emptyList()) }
    var profile by remember(routeId) { mutableStateOf<List<MapSegment>>(emptyList()) }
    var choices by remember { mutableStateOf<List<TrainService>>(emptyList()) }
    var search by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var delayedOnly by remember { mutableStateOf(false) }
    var filters by remember { mutableStateOf(false) }

    val glass = !vision.eco && com.portalpasazera.ui.theme.PortalTheme.isGlass && com.portalpasazera.ui.components.GlassEffects.canBlur()
    var capturing by remember { mutableStateOf(false) }
    fun capture() {
        if (!glass || capturing || !mapView.isAttachedToWindow) return
        capturing = true
        mapView.postDelayed({
            capturing = false
            fun texture(v: View): TextureView? {
                if (v is TextureView) return v
                if (v is ViewGroup) for (i in 0 until v.childCount) texture(v.getChildAt(i))?.let { return it }
                return null
            }
            val t = texture(mapView)
            if (mapView.isAttachedToWindow && t != null && t.isAvailable && t.width > 1 && t.height > 1)
                runCatching { t.getBitmap(t.width/2, t.height/2)?.asImageBitmap() }.getOrNull()?.let { backdrop = it }
        }, 180L)
    }
    DisposableEffect(mapView, owner) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> { visible=true; mapView.onStart() }
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> { visible=false; mapView.onStop() }
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }
    DisposableEffect(mapView) {
        val listener = MapView.OnDidFinishRenderingMapListener { fully -> if (fully) capture() }
        mapView.addOnDidFinishRenderingMapListener(listener)
        onDispose { mapView.removeOnDidFinishRenderingMapListener(listener) }
    }
    DisposableEffect(mapView, mapStyle) {
        ready = false
        var disposed = false
        var removeListener: () -> Unit = {}
        mapView.getMapAsync { m ->
            if (disposed) return@getMapAsync
            map = m
            fun updateViewport() {
                if (disposed || !ready) return
                val camera = m.cameraPosition
                camera.target?.let { lat = it.latitude; lon = it.longitude }
                zoom = camera.zoom
                val b = m.projection.visibleRegion.latLngBounds
                viewport = MapViewport(b.latitudeSouth, b.longitudeEast, b.latitudeNorth, b.longitudeWest, m.cameraPosition.zoom)
                capture()
            }
            m.setStyle(Style.Builder().fromJson(mapStyle)) {
                if (disposed) return@setStyle
                it.installRailLayers()
                it.addSource(GeoJsonSource("position"))
                it.addLayer(CircleLayer("position-dot", "position").withProperties(
                    PropertyFactory.circleColor("#358AFF"), PropertyFactory.circleRadius(7f),
                    PropertyFactory.circleStrokeColor("#FFFFFF"), PropertyFactory.circleStrokeWidth(2.5f)))
                ready = true
                // Restore the last camera, initially centered on the board station when available.
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), zoom))
                updateViewport()
            }
            val idle = MapLibreMap.OnCameraIdleListener { updateViewport() }
            m.addOnCameraIdleListener(idle)
            removeListener = { m.removeOnCameraIdleListener(idle) }
        }
        onDispose { disposed = true; removeListener() }
    }
    LaunchedEffect(if (following) null else viewport, following, vision.eco, replay, visible) {
        if (!visible || replay) return@LaunchedEffect
        if (viewport == null) return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        while (true) {
            val area = viewport ?: break
            try {
                // The rail level keeps local trains while avoiding city-wide bus and tram traffic.
                val railArea = area.copy(zoom = area.zoom.coerceAtMost(8.0))
                segments = try {
                    MapTrips.fetch(railArea, overview = area.zoom <= 8)
                } catch (e: IllegalStateException) {
                    if (railArea.zoom < 7.0) throw e
                    MapTrips.fetch(railArea.copy(zoom = 6.0), overview = false)
                }
                cache[area] = segments
                if (cache.size > 8) cache.remove(cache.keys.first())
                feed = DataSourceStatus.LIVE
                recordFrame(context,segments,Instant.now().epochSecond)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) {
                segments = (cache[area] ?: segments).map { it.copy(train = it.train.copy(dataSource = DataSourceStatus.CACHE)) }
                feed = if (segments.isEmpty()) DataSourceStatus.OFFLINE else DataSourceStatus.CACHE
            }
            kotlinx.coroutines.delay(if (vision.eco) 120_000L else 60_000L)
        }
    }
    val stepMs = if (vision.eco) 3000L else 1000L
    var sampleMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val tick = sampleMs / 1000L
    LaunchedEffect(visible,replay,vision.eco) {
        while (visible && !replay) {
            sampleMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(stepMs)
        }
    }
    val filtered = remember(segments, tracked, delayedOnly, trackedOnly, company, category) {
        segments.filter { part ->
            (company.isEmpty() || operatorCode(part.train.id) == company) &&
                (category.isEmpty() || part.train.number.substringBefore(' ') == category) &&
                (!delayedOnly || part.train.delayMinutes > 0) &&
                (!trackedOnly || tracked.any { it.id == part.train.id && it.date == part.train.serviceDate })
        }
    }
    val active = remember(filtered, sampleMs, selectedSegment, profile) {
        val now = Instant.ofEpochMilli(sampleMs)
        (filtered + listOfNotNull(selectedSegment) + profile).groupBy { it.train.id }.values.mapNotNull { parts ->
            parts.firstNotNullOfOrNull { s -> s.estimate(now)?.let { it to s } }
                ?: if (now >= parts.minOf { it.departure } && now <= parts.maxOf { it.arrival }) {
                    val previous = parts.filter { it.arrival <= now }.maxByOrNull { it.arrival }
                    previous?.let { it.path.last() to it }
                } else null
        }
    }
    val groups = remember(active, zoom, routeId) {
        if (zoom >= 10.0) active.map { listOf(it) }
        else active.filterNot { it.second.train.id == routeId }
            .groupBy { cell(it.first, zoom) }.values.toList() +
            active.filter { it.second.train.id == routeId }.map { listOf(it) }
    }
    LaunchedEffect(routeId) {
        val id = routeId
        routePaths = segments.filter { it.train.id == id }.map { it.path }
        if (id == null) return@LaunchedEffect
        try {
            val train = selectedSegment?.train?.takeIf { it.id == id }
                ?: segments.firstOrNull { it.train.id == id }?.train ?: return@LaunchedEffect
            MapTrips.routeProfile(train)?.let {
                routePaths = listOf(it.path)
                profile = it.sections
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { /* Keep the available map segments. */ }
    }
    LaunchedEffect(map, ready, vision.lines, replay) {
        if(ready) map?.style?.getLayer("rail-lines-layer")?.setProperties(PropertyFactory.visibility(if(replay) "none" else "visible"))
        if(ready) for (layer in listOf("transportation","transportation_name")) map?.style?.getLayer("rail-ref22-$layer")?.setProperties(
            PropertyFactory.visibility(if(vision.lines=="1") "visible" else "none"))
    }
    LaunchedEffect(map, ready, filtered, routeId, routePaths) {
        if (!ready) return@LaunchedEffect
        val style = map?.style ?: return@LaunchedEffect
        routeId?.let { id ->
            style.getLayerAs<org.maplibre.android.style.layers.LineLayer>("route-focus")
                ?.setProperties(org.maplibre.android.style.layers.PropertyFactory.lineColor(railInk(id).rgb))
        }
        val (allLines, selectedLines) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            fun geoJson(paths: List<List<MapPoint>>): String = buildString {
                append("""{"type":"FeatureCollection","features":[""")
                paths.distinct().forEachIndexed { index, path ->
                    if (index > 0) append(',')
                    append("""{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""")
                    path.forEachIndexed { i, p ->
                        if (i > 0) append(',')
                        append('[').append(p.lon).append(',').append(p.lat).append(']')
                    }
                    append("]}}")
                }
                append("]}")
            }
            geoJson(filtered.map { it.path }) to geoJson(routePaths.ifEmpty {
                segments.filter { it.train.id == routeId }.map { it.path }
            })
        }
        style.getSourceAs<GeoJsonSource>("rail-lines")?.setGeoJson(allLines)
        style.getSourceAs<GeoJsonSource>("selected-lines")?.setGeoJson(selectedLines)
    }
    fun open(train: TrainService) {
        touch()
        selectedSegment = active.find { it.second.train.id == train.id }?.second
        viewModel.selectMapTrain(train)
        sheetId = train.id
        following = true
        viewModel.enrichMapTrain()
    }
    fun close() {
        origin=androidx.compose.ui.graphics.TransformOrigin.Center
        sheetId = null
        selectedSegment = null
        following = false
    }
    LaunchedEffect(ready, radarPick.value) {
        val segment = radarPick.value ?: return@LaunchedEffect
        if (ready) {
            open(segment.train)
            selectedSegment = segment
            radarPick.value = null
        }
    }
    val selectedVehicle = active.find { it.second.train.id == routeId }
    val selectedPoint = selectedVehicle?.first
    val section = selectedVehicle?.second?.takeIf {
        tick >= it.departure.epochSecond && tick < it.arrival.epochSecond &&
            it.train.status != ServiceStatus.CANCELLED
    }
    val speed = remember(section) {
        section?.let { sectionSpeedKmh(it.path, it.departure, it.arrival) }
    }
    val motion = visible && !replay && vision.animate
    val nextSample = Instant.ofEpochMilli(sampleMs + stepMs)
    LaunchedEffect(routeId, following, motion, if (following) selectedPoint else null) {
        if (!following || !visible || replay) return@LaunchedEffect
        val camera = map ?: return@LaunchedEffect
        val point = (if (motion) section?.estimate(nextSample) else null) ?: selectedPoint ?: return@LaunchedEffect
        fun trackCamera(update: org.maplibre.android.camera.CameraUpdate, zooming: Boolean) {
            if (!motion) camera.moveCamera(update)
            else if (zooming) camera.easeCamera(update, 680)
            else camera.easeCamera(update, stepMs.toInt(), false)
        }
        if (camera.cameraPosition.tilt > 5 && section != null) {
            val ahead = section.estimate(Instant.ofEpochSecond(tick+4))
            if (ahead != null && ahead != point) {
                val heading = Math.toDegrees(atan2((ahead.lon-point.lon)*cos(Math.toRadians(point.lat)),ahead.lat-point.lat))
                val target = org.maplibre.android.camera.CameraPosition.Builder(camera.cameraPosition)
                    .target(LatLng(point.lat,point.lon)).bearing(heading).zoom(maxOf(13.0,camera.cameraPosition.zoom)).build()
                trackCamera(CameraUpdateFactory.newCameraPosition(target), camera.cameraPosition.zoom < 13.0)
                return@LaunchedEffect
            }
        }
        val pos = camera.projection.toScreenLocation(LatLng(point.lat, point.lon))
        val zoomTarget = maxOf(11.0, camera.cameraPosition.zoom)
        pos.y += mapView.height * .19f * Math.pow(2.0, camera.cameraPosition.zoom - zoomTarget).toFloat()
        trackCamera(CameraUpdateFactory.newLatLngZoom(camera.projection.fromScreenLocation(pos), zoomTarget), camera.cameraPosition.zoom < 11.0)
    }
    val visibleGroups by rememberUpdatedState(if(replay) emptyList() else groups)
    val openCurrent by rememberUpdatedState<(TrainService) -> Unit>({ open(it) })
    DisposableEffect(map, ready) {
        val camera = map
        val listener = MapLibreMap.OnMapClickListener { target ->
            if (camera == null || !ready) return@OnMapClickListener false
            val projection = camera.projection
            val tap = projection.toScreenLocation(target)
            val hits = visibleGroups.mapNotNull { group ->
                val point = group.first().first
                val p = projection.toScreenLocation(LatLng(point.lat, point.lon))
                val distance = hypot(p.x - tap.x, p.y - tap.y) / context.resources.displayMetrics.density
                if (distance <= 20f) distance to group else null
            }.sortedBy { it.first }
            val hit = hits.firstOrNull() ?: return@OnMapClickListener false
            val point = hit.second.first().first
            val trains = hits.takeWhile { it.first <= hit.first + 3f }
                .flatMap { it.second }.map { it.second.train }.distinctBy { it.id }
            when {
                trains.size == 1 -> {
                    origin = androidx.compose.ui.graphics.TransformOrigin(
                        (tap.x/mapView.width.coerceAtLeast(1)).coerceIn(0f,1f),
                        (tap.y/mapView.height.coerceAtLeast(1)).coerceIn(0f,1f))
                    openCurrent(trains.first())
                }
                camera.cameraPosition.zoom < 14 -> camera.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(point.lat, point.lon), camera.cameraPosition.zoom + 2))
                else -> choices = trains
            }
            true
        }
        val attached = ready
        if (attached) camera?.addOnMapClickListener(listener)
        onDispose { if (attached) camera?.removeOnMapClickListener(listener) }
    }
    Box(Modifier.fillMaxSize()) {
        backdrop?.let { bitmap ->
            Canvas(Modifier.fillMaxSize().haze(mapHaze)) {
                drawImage(bitmap, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
            }
        }
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize()
            .onGloballyPositioned { bounds = it.positionInRoot() to it.size })
        if (visible && ready && replay) map?.let { Replay(it) { replay=false } }
        if (!replay) {
        if (ready) map?.let {
            val area=viewport
            if (visible && vision.lines=="1" && area!=null && area.zoom>=10 && !following &&
                area.south<55 && area.north>49 && area.west<24.3 && area.east>14) LineNumbers(it,area)
            if (visible && vision.animate && routeId!=null) RouteFlow(it,routePaths,railInk(routeId).rgb)
            TrainOverlay(it, groups, routeId, nextSample, stepMs, motion)
        }
        MapGlass(if (backdrop != null && glass) mapHaze else null, Modifier.align(Alignment.TopEnd).padding(12.dp)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val led = if (feed == DataSourceStatus.LIVE) Color(0xff34d399) else Color(0xffffc857)
                Box(Modifier.size(16.dp).background(led.copy(alpha = .14f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(8.dp).background(led, CircleShape))
                }
                Text(when (feed) {
                DataSourceStatus.LIVE -> stringResource(R.string.map_live_label) + "  ·  " + active.size
                DataSourceStatus.CACHE -> stringResource(R.string.data_source_cache)
                else -> stringResource(R.string.map_unavailable)
            },
                color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
        Column(Modifier.align(Alignment.TopStart).padding(12.dp).then(if(vision.animate) Modifier.animateContentSize() else Modifier).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(if (toolsOpen) Icons.Rounded.Close else Icons.Rounded.Menu, R.string.vision_tools, 8),
                Triple(Icons.Rounded.Search, R.string.map_search, 2),
                Triple(Icons.Rounded.FilterList, R.string.map_filter, 3),
                Triple(Icons.Rounded.NotificationsNone, R.string.saved_smart_alerts, 4),
                Triple(Icons.Rounded.Navigation, R.string.loc_me, 0),
                Triple(Icons.Rounded.History, R.string.ex_replay, 9),
                Triple(Icons.Rounded.Radar, R.string.radar_title, 6),
                Triple(if (fullMap.value) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, R.string.full_map, 7),
                Triple(Icons.Rounded.Settings, R.string.nav_settings, 5)
            ).filter { toolsOpen || it.third in 7..8 }.forEach { (icon, label, action) ->
                MapGlass(if (backdrop != null && glass) mapHaze else null) {
                    IconButton(enabled = action != 0 || (ready && !locating), onClick = {
                        touch()
                        when (action) {
                            2 -> search = true
                            3 -> filters = true
                            4 -> trackedOnly = !trackedOnly
                            6 -> radar = true
                            9 -> replay = true
                            8 -> toolsOpen = !toolsOpen
                            7 -> fullMap.value = !fullMap.value
                            5 -> onSettings()
                            0 -> locate()
                            else -> map?.animateCamera(CameraUpdateFactory.zoomBy(action.toDouble()))
                        }
                    }) {
                        if (action == 0 && locating) CircularProgressIndicator(Modifier.size(21.dp), strokeWidth = 2.dp)
                        else Icon(icon, stringResource(label), tint = if (action == 0 || (action == 3 && (delayedOnly || company.isNotEmpty() || category.isNotEmpty())) || (action == 4 && trackedOnly)) Color(0xff34d399) else Color.White)
                    }
                }
            }
        }
        Text(stringResource(if (trackedOnly && filtered.isEmpty()) R.string.no_visible_tracked else R.string.map_schedule_estimate), Modifier.align(Alignment.BottomCenter)
            .padding(bottom = 26.dp).background(Color(0xff13191e), CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
            color = Color(0xffb5c2c9), style = MaterialTheme.typography.labelSmall)
    }
    }
    if (choices.isNotEmpty()) MapTrainChoices(choices, { choices = emptyList() }) { train ->
        choices = emptyList()
        open(train)
    }
    if (search) AlertDialog(onDismissRequest = { search = false }, title = { Text(stringResource(R.string.map_search)) },
        text = { Column {
            OutlinedTextField(query, { query = it }, singleLine = true)
            LazyColumn(Modifier.heightIn(max = 260.dp)) {
                items(filtered.map { it.train }.filter {
                    it.number.contains(query.trim(), true) || it.name.orEmpty().contains(query.trim(), true) || it.destination.name.contains(query.trim(), true)
                }.distinctBy { it.id }) { t -> TextButton(onClick = { search = false; open(t) }) { Text(t.number + " · " + t.destination.name) } }
            }
        } }, confirmButton = { TextButton(onClick = { search = false }) { Text(stringResource(R.string.common_back)) } })
    if (radar) RadarPanel({ radar = false }, { segment ->
        radar = false
        selectedSegment = segment
        val point = segment.estimate(Instant.now()) ?: segment.path.first()
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(point.lat, point.lon), 11.0))
        open(segment.train)
        selectedSegment = segment
    })
    if (filters) AlertDialog(onDismissRequest = { filters = false }, title = { Text(stringResource(R.string.map_filter)) },
        text = { LazyColumn {
            item {
                val labels = listOf("OLED", stringResource(R.string.light_map), stringResource(R.string.v2_satellite))
                RailOptions(labels, labels[mode], false) { mode = labels.indexOf(it) }
                if (mode == 2) Text("NASA GIBS · Blue Marble", style = MaterialTheme.typography.labelSmall)
            }
            item { TextButton(onClick = {
                map?.let { m -> m.animateCamera(CameraUpdateFactory.newCameraPosition(org.maplibre.android.camera.CameraPosition.Builder(m.cameraPosition).tilt(if(m.cameraPosition.tilt > 5) 0.0 else 52.0).build())) }
                filters = false
            }) { Text(stringResource(R.string.v2_3d) + " · 2D / 3D") } }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ex_lines), Modifier.weight(1f))
                    Switch(vision.lines == "1", { touch(); vision.lines = if(it) "1" else "0" })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.vision_labels), Modifier.weight(1f))
                    Switch(vision.labels == "1", { touch(); vision.labels = if(it) "1" else "0" })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.vision_heat), Modifier.weight(1f))
                    Switch(vision.heat == "1", { touch(); vision.heat = if(it) "1" else "0" })
                }
                Text(stringResource(R.string.vision_size) + " · " + (vision.marker.toFloat()*100).toInt() + "%")
                Slider(vision.marker.toFloat(), { vision.marker = it.toString() }, valueRange = .7f..1.5f, steps=7)
            }
            item {
                Text(stringResource(R.string.board_carriers))
                OperatorChips((segments.map { operatorCode(it.train.id) } + company).filter { it.isNotBlank() }
                    .distinct().sorted().associateWith { 0 }, company) { company = it }
            }
            item {
                Text(stringResource(R.string.train_category))
                RailOptions(listOf("IC","EIC","EIP","TLK","EC"), category) { category = it }
            }
            item { Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.map_delayed_only), Modifier.weight(1f))
            Switch(delayedOnly, { touch(); delayedOnly = it }) } }
        } }, confirmButton = { TextButton(onClick = { filters = false }) { Text(stringResource(R.string.common_back)) } })
    selectedTrain?.takeIf { it.id == sheetId }?.let { train ->
        val sections = remember(segments, train.id, profile) {
            profile.ifEmpty { segments.filter { it.train.id == train.id }.distinctBy { it.departure }.sortedBy { it.departure } }
        }
        TrainMapSheet(train, tick, speed, origin=origin, sections = sections, fullRoute = profile.isNotEmpty(), onDismiss = { close() },
            onDetails = { close(); onTrainClick(train.id) }, backdrop = backdrop.takeIf { glass },
            tracked = tracked.any { it.id == train.id && it.date == train.serviceDate },
            track = { tracking(train) }, following = following,
            follow = if (selectedPoint != null) ({ following = !following }) else null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapTrainChoices(trains: List<TrainService>, dismiss: () -> Unit, select: (TrainService) -> Unit) {
    val panel = Color(0xff151b22)
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = panel, contentColor = Color.White,
        content = com.portalpasazera.ui.sheetLanguage {
        LazyColumn(
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(stringResource(R.string.map_details), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
            }
            items(trains) { train ->
                Surface(
                    onClick = { select(train) }, color = Color(0xff202833),
                    contentColor = Color.White, shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TrainCategoryBadge(train.category)
                            Spacer(Modifier.width(10.dp))
                            Text(train.number, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("${train.origin.name} → ${train.destination.name}",
                            style = MaterialTheme.typography.bodyLarge)
                        StatusPill(train.status, train.delayMinutes)
                    }
                }
            }
        }
    })
}

/** Samples the rendered map texture at the control position. Falls back to an opaque scrim. */
@Composable
private fun MapGlass(state: HazeState?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(CircleShape).border(.7.dp, Color.White.copy(alpha = .14f), CircleShape)) {
        Box(Modifier.matchParentSize().then(if (state != null) Modifier.refractedGlass(999.dp) else Modifier)
            .portalHaze(state, tint = Color(0xff171e2b)).background(Color(0x44101622)))
        androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}








