package com.portalpasazera.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as NativeCanvas
import android.graphics.Paint
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.annotations.Marker
import org.maplibre.android.camera.CameraUpdateFactory
import java.time.Instant
import kotlin.math.*

private fun cell(p: MapPoint, zoom: Double): Pair<Int, Int> {
    val scale = 256.0 * 2.0.pow(zoom) / 58.0
    val s = sin(Math.toRadians(p.lat.coerceIn(-85.0, 85.0)))
    return floor((p.lon+180)/360*scale).toInt() to
        floor((0.5-ln((1+s)/(1-s))/(4*Math.PI))*scale).toInt()
}

@Composable
fun LiveMapScreen(viewModel: AppViewModel, onTrainClick: (String) -> Unit) {
    val context = LocalContext.current
    val mapStyle = remember(context) {
        context.assets.open("map-dark.json").bufferedReader().use { it.readText() }
    }
    val owner = LocalLifecycleOwner.current
    val board by viewModel.board.collectAsStateWithLifecycle()
    val selectedTrain by viewModel.selectedTrain.collectAsStateWithLifecycle()
    val mapView = remember(context) {
        MapLibre.getInstance(context)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true)).also { it.onCreate(null) }
    }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var ready by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf<MapViewport?>(null) }
    val cache = remember { LinkedHashMap<MapViewport, List<MapSegment>>() }
    var segments by remember { mutableStateOf<List<MapSegment>>(emptyList()) }
    var feed by remember { mutableStateOf(DataSourceStatus.NO_SOURCE) }
    var backdrop by remember { mutableStateOf<ImageBitmap?>(null) }
    val mapHaze = remember { HazeState() }
    var bounds by remember { mutableStateOf(Offset.Zero to IntSize.Zero) }
    var sheetId by remember { mutableStateOf<String?>(null) }
    var routeId by remember { mutableStateOf<String?>(null) }
    var routePaths by remember { mutableStateOf<List<List<MapPoint>>>(emptyList()) }
    var choices by remember { mutableStateOf<List<TrainService>>(emptyList()) }
    var search by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var delayedOnly by remember { mutableStateOf(false) }
    var filters by remember { mutableStateOf(false) }

    val glass = com.portalpasazera.ui.theme.PortalTheme.isGlass && com.portalpasazera.ui.components.GlassEffects.canBlur()
    fun capture() {
        if (!glass) return
        mapView.post {
            fun texture(v: View): TextureView? {
                if (v is TextureView) return v
                if (v is ViewGroup) for (i in 0 until v.childCount) texture(v.getChildAt(i))?.let { return it }
                return null
            }
            val t = texture(mapView)
            if (mapView.isAttachedToWindow && t != null && t.isAvailable && t.width > 1 && t.height > 1)
                runCatching { t.getBitmap(t.width/2, t.height/2)?.asImageBitmap() }.getOrNull()?.let { backdrop = it }
        }
    }
    DisposableEffect(mapView, owner) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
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
    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            map = m
            fun updateViewport() {
                val b = m.projection.visibleRegion.latLngBounds
                viewport = MapViewport(b.latitudeSouth, b.longitudeEast, b.latitudeNorth, b.longitudeWest, m.cameraPosition.zoom)
                capture()
            }
            m.setStyle(Style.Builder().fromJson(mapStyle)) {
                it.addSource(GeoJsonSource("rail-lines"))
                it.addLayer(LineLayer("rail-lines-layer", "rail-lines").withProperties(PropertyFactory.lineColor("#34D399"), PropertyFactory.lineWidth(3f)))
                it.addSource(GeoJsonSource("selected-lines"))
                it.addLayer(LineLayer("selected-lines-layer", "selected-lines").withProperties(PropertyFactory.lineColor("#34d399"), PropertyFactory.lineWidth(6f)))
                ready = true
                // Initial camera is a geographic overview of Poland.
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(52.23, 21.01), 11.0))
                updateViewport()
            }
            m.addOnCameraIdleListener { updateViewport() }
        }
    }
    LaunchedEffect(viewport) {
        val area = viewport ?: return@LaunchedEffect
        kotlinx.coroutines.delay(350)
        while (true) {
            try {
                segments = MapTrips.fetch(area)
                cache[area] = segments
                if (cache.size > 8) cache.remove(cache.keys.first())
                feed = DataSourceStatus.LIVE
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) {
                segments = (cache[area] ?: segments).map { it.copy(train = it.train.copy(dataSource = DataSourceStatus.CACHE)) }
                feed = if (segments.isEmpty()) DataSourceStatus.OFFLINE else DataSourceStatus.CACHE
            }
            kotlinx.coroutines.delay(60_000)
        }
    }
    var tick by remember { mutableLongStateOf(Instant.now().epochSecond) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(15_000); tick = Instant.now().epochSecond } }
    val active = remember(segments, tick, delayedOnly) {
        val now = Instant.ofEpochSecond(tick)
        segments.groupBy { it.train.id }.values.mapNotNull { parts ->
            parts.firstNotNullOfOrNull { s -> s.estimate(now)?.let { it to s } }
                ?: if (now >= parts.minOf { it.departure } && now <= parts.maxOf { it.arrival }) {
                    val previous = parts.filter { it.arrival <= now }.maxByOrNull { it.arrival }
                    previous?.let { it.path.last() to it }
                } else null
        }
            .filter { !delayedOnly || it.second.train.delayMinutes > 0 }
    }
    val clusters = remember(active, viewport?.zoom?.toInt()) {
        active.groupBy { cell(it.first, (viewport?.zoom ?: 9.0).toInt().toDouble()) }
    }
    val markers = remember { mutableListOf<Marker>() }
    LaunchedEffect(routeId) {
        routePaths = emptyList()
        val id = routeId ?: return@LaunchedEffect
        try {
            routePaths = MapTrips.routeGeometry(id)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { /* Keep the available map segments. */ }
    }
    LaunchedEffect(map, ready, segments, routeId, routePaths) {
        val style = map?.style ?: return@LaunchedEffect
        if (!ready) return@LaunchedEffect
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
            geoJson(segments.map { it.path }) to geoJson(routePaths.ifEmpty {
                segments.filter { it.train.id == routeId }.map { it.path }
            })
        }
        style.getSourceAs<GeoJsonSource>("rail-lines")?.setGeoJson(allLines)
        style.getSourceAs<GeoJsonSource>("selected-lines")?.setGeoJson(selectedLines)
    }
    LaunchedEffect(map, ready, clusters) {
        val m = map ?: return@LaunchedEffect
        if (!ready) return@LaunchedEffect
        markers.forEach { m.removeMarker(it) }
        markers.clear()
        val markerTrains = mutableMapOf<Long, List<TrainService>>()
        clusters.values.forEach { group ->
            val (point, segment) = group.first()
            val bitmap = Bitmap.createBitmap(84, 84, Bitmap.Config.ARGB_8888)
            val canvas = NativeCanvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val a = segment.path.first(); val b = segment.path.last()
            val angle = Math.toDegrees(atan2(-(b.lat-a.lat), (b.lon-a.lon)*cos(Math.toRadians(point.lat)))).toFloat()
            canvas.save()
            canvas.rotate(angle, 42f, 42f)
            paint.color = 0xff0b0f12.toInt()
            canvas.drawRoundRect(12f, 28f, 72f, 56f, 12f, 12f, paint)
            paint.color = if (group.any { it.second.train.delayMinutes > 0 }) 0xffffc857.toInt() else 0xff34d399.toInt()
            canvas.drawRoundRect(15f, 31f, 69f, 53f, 9f, 9f, paint)
            paint.color = 0xff176c53.toInt()
            if (group.size == 1) {
                canvas.drawRect(31f, 31f, 33f, 53f, paint)
                canvas.drawRect(49f, 31f, 51f, 53f, paint)
            } else {
                paint.textSize = 19f; paint.textAlign = Paint.Align.CENTER
                canvas.drawText(group.size.toString(), 42f, 48f, paint)
            }
            canvas.restore()
            val marker = m.addMarker(MarkerOptions().position(LatLng(point.lat, point.lon))
                .icon(IconFactory.getInstance(context).fromBitmap(bitmap)))
            markers.add(marker)
            markerTrains[marker.id] = group.map { it.second.train }.distinctBy { it.id }
        }
        m.setOnMarkerClickListener { marker ->
            val trains = markerTrains[marker.id].orEmpty()
            if (trains.size == 1) {
                viewModel.selectMapTrain(trains.first())
                sheetId = trains.first().id
                routeId = trains.first().id
                viewModel.enrichMapTrain()
            } else choices = trains
            true
        }
    }
    Box(Modifier.fillMaxSize()) {
        backdrop?.let { bitmap ->
            Canvas(Modifier.fillMaxSize().haze(mapHaze)) {
                drawImage(bitmap, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
            }
        }
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize()
            .onGloballyPositioned { bounds = it.positionInRoot() to it.size })
        MapGlass(if (backdrop != null && glass) mapHaze else null, Modifier.align(Alignment.TopEnd).padding(12.dp)) {
            Text("●  " + when (feed) {
                DataSourceStatus.LIVE -> stringResource(R.string.map_live_label)
                DataSourceStatus.CACHE -> stringResource(R.string.data_source_cache)
                else -> stringResource(R.string.map_unavailable)
            },
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp), color = Color(0xff34d399))
        }
        Column(Modifier.align(Alignment.TopStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(Icons.Rounded.Search, R.string.map_search, 2),
                Triple(Icons.Rounded.FilterList, R.string.map_filter, 3),
                Triple(Icons.Rounded.Add, R.string.map_zoom_in, 1),
                Triple(Icons.Rounded.Remove, R.string.map_zoom_out, -1),
                Triple(Icons.Rounded.MyLocation, R.string.map_center, 0)
            ).forEach { (icon, label, action) ->
                MapGlass(if (backdrop != null && glass) mapHaze else null) {
                    IconButton(onClick = {
                        when (action) {
                            2 -> search = true
                            3 -> filters = true
                            0 -> map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(52.23, 21.01), 11.0))
                            else -> map?.animateCamera(CameraUpdateFactory.zoomBy(action.toDouble()))
                        }
                    }) { Icon(icon, stringResource(label)) }
                }
            }
        }
        Text(stringResource(R.string.map_schedule_estimate), Modifier.align(Alignment.BottomCenter)
            .padding(bottom = 26.dp).background(Color(0xff13191e), CircleShape).padding(horizontal = 12.dp, vertical = 5.dp),
            color = Color(0xffb5c2c9), style = MaterialTheme.typography.labelSmall)
    }
    fun open(train: TrainService) {
        viewModel.selectMapTrain(train); sheetId = train.id; routeId = train.id; viewModel.enrichMapTrain()
    }
    if (choices.isNotEmpty()) MapTrainChoices(choices, { choices = emptyList() }) { train ->
        choices = emptyList()
        open(train)
    }
    if (search) AlertDialog(onDismissRequest = { search = false }, title = { Text(stringResource(R.string.map_search)) },
        text = { Column {
            OutlinedTextField(query, { query = it }, singleLine = true)
            LazyColumn(Modifier.heightIn(max = 260.dp)) {
                items(segments.map { it.train }.distinctBy { it.id }.filter {
                    it.title.contains(query, true) || it.destination.name.contains(query, true)
                }) { t -> TextButton(onClick = { search = false; open(t) }) { Text(t.title + " · " + t.destination.name) } }
            }
        } }, confirmButton = { TextButton(onClick = { search = false }) { Text(stringResource(R.string.common_back)) } })
    if (filters) AlertDialog(onDismissRequest = { filters = false }, title = { Text(stringResource(R.string.map_filter)) },
        text = { Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.map_delayed_only), Modifier.weight(1f))
            Switch(delayedOnly, { delayedOnly = it })
        } }, confirmButton = { TextButton(onClick = { filters = false }) { Text(stringResource(R.string.common_back)) } })
    selectedTrain?.takeIf { it.id == sheetId }?.let { train ->
        TrainMapSheet(train, onDismiss = { sheetId = null }, onDetails = { sheetId = null; onTrainClick(train.id) }, backdrop = backdrop.takeIf { glass })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapTrainChoices(trains: List<TrainService>, dismiss: () -> Unit, select: (TrainService) -> Unit) {
    val panel = Color(0xff151b22)
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = panel, contentColor = Color.White) {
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
    }
}

/** Samples the rendered map texture at the control position. Falls back to an opaque scrim. */
@Composable
private fun MapGlass(state: HazeState?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(CircleShape)) {
        Box(Modifier.matchParentSize().portalHaze(state))
        androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}








