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
import androidx.compose.ui.graphics.nativeCanvas
import org.json.JSONObject
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.geometry.LatLng

internal fun railStyle(raw:String, light:Boolean):String {
    val root=JSONObject(raw)
    val source=root.getJSONObject("sources")
    if (!source.has("openmaptiles")) return raw
    for (layer in listOf("transportation","transportation_name")) {
        root.getJSONArray("layers").put(JSONObject("""
            {"id":"rail-ref22-$layer","type":"symbol","source":"openmaptiles",
            "source-layer":"$layer","minzoom":9,
            "filter":["all",["==","class","rail"],["has","ref"]],
            "layout":{"symbol-placement":"line","symbol-spacing":340,"text-field":"{ref}",
            "text-font":["Noto Sans Regular"],"text-size":12,"text-offset":[0,1]},
            "paint":{"text-color":"${if(light) "#065444" else "#b1fada"}",
            "text-halo-color":"${if(light) "#ffffff" else "#0a1417"}","text-halo-width":2}}
        """))
    }
    return root.toString()
}

@Composable
internal fun RouteFlow(map:MapLibreMap, paths:List<List<MapPoint>>, rgb:Int) {
    val sampled=remember(paths) { paths.filter { it.size>=2 }.map { line ->
        if(line.size<=600) line else List(600){ line[it*line.lastIndex/599] }
    } }
    val screen=remember { android.graphics.Path() }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(map) {
        val listener=MapLibreMap.OnCameraMoveListener { revision++ }
        map.addOnCameraMoveListener(listener)
        onDispose { map.removeOnCameraMoveListener(listener) }
    }
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(map) {
        while(isActive) {
            phase=android.os.SystemClock.uptimeMillis()%2000 / 2000f
            delay(40)
        }
    }
    val ink=remember(rgb) { android.graphics.Paint(1).apply {
        color=if (android.graphics.Color.luminance(rgb)>.68f) 0xff0a6052.toInt() else android.graphics.Color.WHITE
        alpha=190
        style=android.graphics.Paint.Style.STROKE
        strokeCap=android.graphics.Paint.Cap.ROUND
    } }
    val last=remember(sampled) { intArrayOf(-1) }
    Canvas(Modifier.fillMaxSize()) {
        if(last[0]!=revision) {
            last[0]=revision
            val projection=map.projection
            screen.reset()
            sampled.forEach { line -> line.forEachIndexed { i,pt ->
                val p=projection.toScreenLocation(LatLng(pt.lat,pt.lon))
                if(i==0)screen.moveTo(p.x,p.y) else screen.lineTo(p.x,p.y)
            } }
        }
        ink.strokeWidth=2.dp.toPx()
        ink.pathEffect=android.graphics.DashPathEffect(floatArrayOf(9*density,63*density),72*density*(1-phase))
        drawContext.canvas.nativeCanvas.drawPath(screen,ink)
    }
}
