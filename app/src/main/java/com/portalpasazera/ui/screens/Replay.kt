package com.portalpasazera.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.portalpasazera.R
import com.portalpasazera.data.*
import com.portalpasazera.ui.LocalVision
import kotlinx.coroutines.*
import java.time.*
import kotlin.math.*
import java.io.*
import java.util.zip.*
import androidx.compose.ui.graphics.nativeCanvas
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.geometry.LatLng
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*

internal data class Trace(val number:String, val rgb:Int, val points:List<MapPoint>)
internal data class Frame(val time:Long, val traces:List<Trace>)
internal const val HISTORY = 10800L

private fun folder(context: android.content.Context) = File(context.cacheDir,"replay22")
internal fun recordings(context: android.content.Context, now:Long) =
    folder(context).listFiles().orEmpty().filter {
        it.name.toLongOrNull()?.let { t -> t in now-HISTORY..now } == true
    }.sortedBy { it.name }

// Bound the cache by age, space and sample count. No location fixes or user IDs are stored.
internal suspend fun recordFrame(context:android.content.Context, segments:List<MapSegment>, now:Long) =
    withContext(Dispatchers.IO) {
        try {
            val dir = folder(context)
            dir.mkdirs()
            val old = dir.listFiles().orEmpty().sortedByDescending { it.name }
            var bytes = 0L
            for (file in old) {
                val time = file.name.toLongOrNull() ?: continue
                if (time < now-HISTORY || (bytes + file.length()) > 20_000_000L) file.delete()
                else bytes += file.length()
            }
            if (old.any { now-(it.name.toLongOrNull() ?: 0) in 0..44 }) return@withContext
            val traces = segments.asSequence().filter { now >= it.departure.epochSecond && now < it.arrival.epochSecond }
                .distinctBy { it.train.id }.take(2000).map { s ->
                    Trace(s.train.number.take(28), railInk(s.train.id).rgb, (0..6).mapNotNull {
                        s.estimate(Instant.ofEpochSecond(now+10*it))
                    })
                }.filter { it.points.isNotEmpty() }.toList()
            if (traces.isEmpty()) return@withContext
            val tmp = File(dir,"writing")
            DataOutputStream(GZIPOutputStream(tmp.outputStream().buffered())).use { out ->
                out.writeInt(traces.size)
                for (trace in traces) {
                    out.writeUTF(trace.number)
                    out.writeInt(trace.rgb)
                    out.writeInt(trace.points.size)
                    trace.points.forEach { out.writeDouble(it.lat); out.writeDouble(it.lon) }
                }
            }
            tmp.renameTo(File(dir,now.toString()))
        } catch (_: IOException) { /* Cache eviction must not affect live map. */ }
    }

private fun readFrame(file: File): Frame? = runCatching {
    DataInputStream(GZIPInputStream(file.inputStream().buffered())).use { input ->
        Frame(file.name.toLong(), List(input.readInt().also { require(it in 1..2000) }) {
            Trace(input.readUTF(),input.readInt(),List(input.readInt().also { require(it in 1..7) }) {
                MapPoint(input.readDouble(),input.readDouble())
            })
        })
    }
}.getOrNull()

internal fun interpolate(points:List<MapPoint>, seconds:Float):MapPoint? {
    val step = seconds / 10f
    if (!step.isFinite() || step < 0 || step >= points.size) return null
    val a = points[step.toInt()]
    val b = points.getOrNull(step.toInt()+1) ?: return a
    val f = step % 1
    return MapPoint(a.lat+(b.lat-a.lat)*f,a.lon+(b.lon-a.lon)*f)
}

@Composable
internal fun BoxScope.Replay(map:MapLibreMap, close:()->Unit) {
    val context = LocalContext.current
    val files by produceState<List<File>?>(null) {
        value = withContext(Dispatchers.IO) { recordings(context,Instant.now().epochSecond) }
    }
    var index by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableFloatStateOf(0f) }
    val motion=LocalVision.current.animate
    var query by remember { mutableStateOf("") }
    var rate by remember { mutableIntStateOf(10) }
    var playing by remember { mutableStateOf(motion) }
    var redraw by remember { mutableIntStateOf(0) }
    DisposableEffect(map) {
        val listener = MapLibreMap.OnCameraMoveListener { redraw++ }
        map.addOnCameraMoveListener(listener)
        onDispose { map.removeOnCameraMoveListener(listener) }
    }
    val file = files?.getOrNull(index)
    val frame by produceState<Frame?>(null,file) {
        value = null
        if (file!=null) value = withContext(Dispatchers.IO) { readFrame(file) }
    }
    val eco = LocalVision.current.eco
    LaunchedEffect(playing,frame,eco,rate) {
        if (!playing || frame==null) return@LaunchedEffect
        val last = files.orEmpty().lastIndex
        val span = minOf(60L,(files?.getOrNull(index+1)?.name?.toLongOrNull() ?: Long.MAX_VALUE)-frame!!.time)
        while (seconds < span) {
            delay(if(eco) 200 else 50)
            seconds = minOf(span.toFloat(),seconds + rate * (if(eco) .2f else .05f))
        }
        if(index<last) { index++; seconds=0f } else playing=false
    }
    LaunchedEffect(frame?.time) {
        val points=frame?.traces?.mapNotNull { it.points.firstOrNull() }.orEmpty()
        if(points.isEmpty())return@LaunchedEffect
        val projection=map.projection
        val visible=projection.visibleRegion.latLngBounds
        if(points.none { visible.contains(LatLng(it.lat,it.lon)) }) {
            val p=points[points.size/2]
            map.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLng(LatLng(p.lat,p.lon)))
        }
    }
    val ink = remember { android.graphics.Paint(1).apply { isFakeBoldText=true } }
    Canvas(Modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE") val refresh = redraw
        val projection = map.projection
        val canvas = drawContext.canvas.nativeCanvas
        val labels = map.cameraPosition.zoom >= 10
        frame?.traces?.forEach { trace ->
            if(query.isNotBlank() && !trace.number.contains(query.trim(),true)) return@forEach
            val pt = interpolate(trace.points,seconds) ?: return@forEach
            val p = projection.toScreenLocation(LatLng(pt.lat,pt.lon))
            if(p.x !in 0f..size.width || p.y !in 0f..size.height)return@forEach
            val r = 5.dp.toPx()
            ink.color = 0xff091620.toInt()
            canvas.drawCircle(p.x,p.y,r+2.dp.toPx(),ink)
            ink.color = trace.rgb
            canvas.drawCircle(p.x,p.y,r,ink)
            if(labels) {
                ink.textSize = 11.dp.toPx()
                ink.color = 0xe5091620.toInt()
                canvas.drawRoundRect(p.x+r,p.y-2*r,p.x+3*r+ink.measureText(trace.number),p.y+2*r,r,r,ink)
                ink.color = -1
                canvas.drawText(trace.number,p.x+2*r,p.y+r*.8f,ink)
            }
        }
    }
    Surface(Modifier.align(Alignment.BottomCenter).padding(16.dp),shape=RoundedCornerShape(24.dp),color=Color(0xf3131e28),contentColor=Color.White) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                IconButton(enabled=frame!=null,onClick={
                    if (!playing && seconds >= 60) { index=0;seconds=0f }
                    playing=!playing
                }) { Icon(if(playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,stringResource(R.string.ex_play)) }
                val time=frame?.let { Instant.ofEpochSecond(it.time+seconds.toLong()).atZone(RailwayClock.zone).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm:ss")) }
                Text("Replay  ·  "+(time ?: "—"),Modifier.weight(1f),color=Color(0xff56e6b4))
                IconButton(close){Icon(Icons.Rounded.Close,stringResource(R.string.common_close))}
            }
            if(files==null) LinearProgressIndicator()
            else if(files.isNullOrEmpty()) Text(stringResource(R.string.ex_empty))
            else {
                OutlinedTextField(query,{query=it.take(32)}, singleLine=true,
                    modifier=Modifier.fillMaxWidth(),label={Text(stringResource(R.string.map_search))},
                    colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White,
                        unfocusedLabelColor=Color.LightGray,focusedLabelColor=Color.White))
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(1,5,10,50,100).forEach { n ->
                        TextButton({rate=n}) { Text("×"+n,color=if(rate==n) Color(0xff56e6b4) else Color.White) }
                    }
                }
                val last=files.orEmpty().lastIndex
                Slider(index+seconds/60f,{ x ->
                    playing=false
                    index=x.toInt().coerceIn(0,last)
                    seconds=(x-index)*60
                },valueRange=0f..(last+1f))
                Text(stringResource(R.string.ex_record),style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}
