package com.portalpasazera.ui.screens

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.draw.clipToBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.geometry.LatLng
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.portalpasazera.data.MapPoint
import com.portalpasazera.data.MapSegment
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.*
import org.maplibre.android.style.layers.*
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.*

internal typealias Vehicle = Pair<MapPoint, MapSegment>

// Tangent to the closest segment in a local east/north frame.
internal fun direction(point: MapPoint, path: List<MapPoint>): Float {
    val scale = cos(Math.toRadians(point.lat))
    var best = Double.POSITIVE_INFINITY
    var angle = 0f
    for (i in 1 until path.size) {
        val a = path[i-1]
        val b = path[i]
        val x = (a.lon - point.lon) * scale
        val y = a.lat - point.lat
        val dx = (b.lon - a.lon) * scale
        val dy = b.lat - a.lat
        val length2 = dx*dx + dy*dy
        if (length2 == 0.0) continue
        val t = (-(x*dx + y*dy) / length2).coerceIn(0.0, 1.0)
        val d = (x+t*dx).pow(2) + (y+t*dy).pow(2)
        if (d < best) {
            best = d
            angle = Math.toDegrees(atan2(-dy, dx)).toFloat()
        }
    }
    return angle
}

internal enum class RailInk(val rgb: Int) {
    KM(0xff34de94.toInt()), SKM(0xffff565f.toInt()), IC(0xff509aff.toInt()),
    PR(0xffff9955.toInt()), KD(0xffffdb56.toInt()), KS(0xff87dcff.toInt()),
    LKA(0xffc893ff.toInt()), KW(0xffff87be.toInt()), WKD(0xff4befe9.toInt()),
    KML(0xffc4ef67.toInt()), RJ(0xfffcb822.toInt()), SKMT(0xfffc7794.toInt()),
    ARR(0xff23cfec.toInt()), SKPL(0xffe6baff.toInt()), PKA(0xffaebfff.toInt()),
    OTHER(0xfff4f7ff.toInt())
}

internal fun operatorCode(id: String) = id.substringAfter("_PLK_", "").substringBefore('_').ifBlank { "—" }
internal fun railInk(id: String): RailInk {
    val code = operatorCode(id)
    return RailInk.entries.find { it.name == code } ?: when(code) {
        "POLREGIO" -> RailInk.PR
        "KMAL" -> RailInk.KML
        "—" -> RailInk.OTHER
        else -> RailInk.entries[Math.floorMod(code.hashCode(), RailInk.entries.size - 1)]
    }
}

private fun carriage(color: Int, late: Boolean): Bitmap {
    val bitmap = Bitmap.createBitmap(96, 40, Bitmap.Config.ARGB_8888)
    bitmap.density = 480
    val canvas = Canvas(bitmap)
    val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    pen.color = 0xff06261e.toInt()
    canvas.drawRoundRect(1f, 4f, 95f, 36f, 13f, 13f, pen)
    pen.color = color
    canvas.drawRoundRect(4f, 7f, 31f, 33f, 4f, 4f, pen)
    canvas.drawRoundRect(33f, 7f, 59f, 33f, 4f, 4f, pen)
    canvas.drawRoundRect(61f, 7f, 92f, 33f, 13f, 13f, pen)
    canvas.drawRect(61f, 7f, 74f, 33f, pen)
    pen.color = 0xff182336.toInt()
    canvas.drawRoundRect(81f, 11f, 87f, 29f, 3f, 3f, pen)
    if (late) {
        pen.color = 0xffffb649.toInt()
        canvas.drawRect(4f, 8f, 12f, 32f, pen)
    }
    return bitmap
}

internal fun Style.installRailLayers() {
    addSource(GeoJsonSource("rail-lines"))
    addLayer(LineLayer("rail-lines-layer", "rail-lines").withProperties(
        lineColor("#58baa2"), lineWidth(1.7f), lineJoin("round"), lineCap("round"),
        lineOpacity(interpolate(linear(), zoom(), stop(6, .32f), stop(11, .83f), stop(14, .75f), stop(16, 0f)))))
    addSource(GeoJsonSource("selected-lines"))
    addLayer(LineLayer("route-halo", "selected-lines").withProperties(
        lineColor("#34D399"), lineWidth(11f), lineOpacity(.2f), lineJoin("round"), lineCap("round")))
    addLayer(LineLayer("route-focus", "selected-lines").withProperties(
        lineColor("#34D399"), lineWidth(4f), lineJoin("round"), lineCap("round")))
}

// MapLibre can drop symbols during style placement. Draw in screen space above the texture,
// sharing the same projection as hit testing and invalidating on camera motion.
@androidx.compose.runtime.Composable
internal fun TrainOverlay(map: MapLibreMap, groups: List<List<Vehicle>>, selected: String?,
                          next: java.time.Instant, stepMs: Long, motion: Boolean) {
    val frame = remember(map) { mutableIntStateOf(0) }
    DisposableEffect(map) {
        val motion = MapLibreMap.OnCameraMoveListener { frame.intValue++ }
        val idle = MapLibreMap.OnCameraIdleListener { frame.intValue++ }
        map.addOnCameraMoveListener(motion)
        map.addOnCameraIdleListener(idle)
        onDispose {
            map.removeOnCameraMoveListener(motion)
            map.removeOnCameraIdleListener(idle)
        }
    }
    val icons = remember { RailInk.entries.map { carriage(it.rgb, false) to carriage(it.rgb, true) } }
    val colors = remember(groups) { groups.map { group ->
        val first = railInk(group.first().second.train.id)
        if (group.all { railInk(it.second.train.id) == first }) first else RailInk.OTHER
    } }
    val headings = remember(groups) { groups.map { direction(it.first().first, it.first().second.path) } }
    val captions = remember { java.util.IdentityHashMap<MapSegment,String>() }
    androidx.compose.runtime.SideEffect {
        if(captions.size > 512) captions.clear()
    }
    val ink = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    } }
    val fraction = remember(next, motion) { androidx.compose.animation.core.Animatable(0f) }
    val targets = remember(groups, next, motion) {
        groups.map { g -> if(motion && g.size == 1) g.first().second.estimate(next) else null }
    }
    val vision = com.portalpasazera.ui.LocalVision.current
    val heat = remember { android.graphics.RadialGradient(0f,0f,1f,0x68ff8032,0x00ff8032,android.graphics.Shader.TileMode.CLAMP) }
    LaunchedEffect(fraction, groups.isEmpty()) {
        if(motion && groups.isNotEmpty()) fraction.animateTo(1f, androidx.compose.animation.core.tween(stepMs.toInt(), easing = androidx.compose.animation.core.LinearEasing))
    }
    val area = remember { android.graphics.RectF() }
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize().clipToBounds()) {
        @Suppress("UNUSED_VARIABLE") val redraw = frame.intValue
        val projection = map.projection
        val bearing = map.cameraPosition.bearing.toFloat()
        val canvas = drawContext.canvas.nativeCanvas
        val unit = density * vision.marker.toFloat()
        val labels = map.cameraPosition.zoom >= 10 && vision.labels == "1"
        val r = 18 * unit
        area.set(-14 * unit, -5.83f * unit, 14 * unit, 5.83f * unit)
        groups.forEachIndexed { index, group ->
            val (pt, segment) = group.first()
            val target = targets[index] ?: pt
            val f = fraction.value
            val p = projection.toScreenLocation(LatLng(pt.lat+(target.lat-pt.lat)*f,pt.lon+(target.lon-pt.lon)*f))
            if (p.x < -r || p.y < -r || p.x > size.width + r || p.y > size.height + r) return@forEachIndexed
            canvas.save()
            canvas.translate(p.x, p.y)
            ink.style = Paint.Style.FILL
            if (vision.heat == "1") {
                val radius = density * (32 + 5 * group.size.coerceAtMost(14))
                canvas.save()
                canvas.scale(radius,radius)
                ink.shader = heat
                ink.alpha = 255
                canvas.drawCircle(0f,0f,1f,ink)
                ink.shader = null
                canvas.restore()
            }
            if (group.size > 1) {
                ink.color = 0xff06261e.toInt()
                canvas.drawCircle(0f,0f,13*unit,ink)
                ink.color = colors[index].rgb
                canvas.drawCircle(0f,0f,11.5f*unit,ink)
                ink.color = 0xff06261e.toInt()
                ink.textSize = 11 * unit
                canvas.drawText(group.size.toString(), 0f, 4*unit, ink)
            } else {
                if (segment.train.id == selected) {
                    ink.color = 0x33ffffff
                    canvas.drawCircle(0f,0f,r,ink)
                    ink.color = android.graphics.Color.WHITE
                    ink.style = Paint.Style.STROKE
                    ink.strokeWidth = 2 * unit
                    canvas.drawCircle(0f,0f,r,ink)
                    ink.style = Paint.Style.FILL
                }
                if (labels || selected == segment.train.id) {
                    val text = if(selected == segment.train.id || map.cameraPosition.zoom >= 13) captions.getOrPut(segment) {
                        val speed=sectionSpeedKmh(segment.path,segment.departure,segment.arrival)
                        segment.train.number.take(16) + (speed?.let { "  ·  ≈$it km/h" } ?: "")
                    } else segment.train.number.take(14)
                    ink.textSize = 11 * density
                    val half = ink.measureText(text)/2 + 5*density
                    ink.color = 0xed10171f.toInt()
                    canvas.drawRoundRect(-half,-r-18*density,half,-r,6*density,6*density,ink)
                    ink.color = colors[index].rgb
                    canvas.drawRoundRect(-half,-r-17*density,-half+2*density,-r-density,density,density,ink)
                    ink.color = android.graphics.Color.WHITE
                    canvas.drawText(text,0f,-r-5*density,ink)
                }
                ink.color = colors[index].rgb
                canvas.rotate(headings[index] - bearing)
                ink.strokeWidth = 2 * unit
                canvas.drawLine(16*unit,-3*unit,19*unit,0f,ink)
                canvas.drawLine(16*unit,3*unit,19*unit,0f,ink)
                val pair = icons[colors[index].ordinal]
                canvas.drawBitmap(if (segment.train.delayMinutes > 0) pair.second else pair.first, null, area, ink)
            }
            canvas.restore()
        }
    }
}
