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
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.geometry.LatLng
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

private const val EARTH=6378137.0
internal fun mercatorX(lon:Double) = EARTH*Math.toRadians(lon)
internal fun mercatorY(lat:Double) = EARTH*asinh(tan(Math.toRadians(lat.coerceIn(-85.0,85.0))))
internal fun geographic(x:Double,y:Double) = MapPoint(Math.toDegrees(atan(sinh(y/EARTH))),Math.toDegrees(x/EARTH))

private data class LineRef(val number:Int,val point:MapPoint)
private val plkClient by lazy {
    OkHttpClient.Builder().callTimeout(10,java.util.concurrent.TimeUnit.SECONDS).build()
}

// PKP PLK SILK public WMS. Only a viewport, never a location fix or trip ID.
private fun references(area:MapViewport):List<LineRef> {
    val west=mercatorX(area.west)
    val east=mercatorX(area.east)
    val south=mercatorY(area.south)
    val north=mercatorY(area.north)
    val box=listOf(west,south,east,north).joinToString(","){ it.roundToInt().toString() }
    val layer="WMS_SILK_linie_kolejowe"
    val url="https://mapa.plk-sa.pl:8443/geoserver/SILK/wms?service=WMS&version=1.1.1"+
        "&request=GetFeatureInfo&layers=$layer&query_layers=$layer&styles=&SRS=EPSG:3857"+
        // The WMS limits the pixel buffer. Sample the viewport on a coarse grid.
        "&BBOX=$box&width=16&height=16&format=image/png&info_format=application/json"+
        "&X=8&Y=8&buffer=8&feature_count=32"
    return plkClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
        if(!response.isSuccessful) return@use emptyList()
        val body=response.body ?: return@use emptyList()
        if(body.source().request(6L*1024*1024)) return@use emptyList()
        val features=JSONObject(body.string()).getJSONArray("features")
        val results=mutableListOf<LineRef>()
        for(i in 0 until features.length()) {
            val f=features.getJSONObject(i)
            val number=f.getJSONObject("properties").optInt("NUMER",-1)
            if(number<0)continue
            val geometry=f.optJSONObject("geometry") ?: continue
            val points=geometry.optJSONArray("coordinates") ?: continue
            fun line(path:JSONArray) {
                val visible=mutableListOf<MapPoint>()
                for (j in 0 until path.length()) {
                    val p=path.optJSONArray(j) ?: continue
                    val x=p.optDouble(0)
                    val y=p.optDouble(1)
                    if(x in west..east && y in south..north)visible.add(geographic(x,y))
                }
                if(visible.isNotEmpty())results.add(LineRef(number,visible[visible.size/2]))
            }
            when(geometry.optString("type")) {
                "LineString" -> line(points)
                "MultiLineString" -> for(j in 0 until points.length())line(points.getJSONArray(j))
            }
        }
        results.distinctBy { it.number }
    }
}

@Composable
internal fun BoxScope.LineNumbers(map:MapLibreMap, area:MapViewport) {
    var labels by remember(map){mutableStateOf(emptyList<LineRef>())}
    var moving by remember(map){mutableStateOf(false)}
    DisposableEffect(map) {
        val move=MapLibreMap.OnCameraMoveListener {moving=true}
        val stop=MapLibreMap.OnCameraIdleListener {moving=false}
        map.addOnCameraMoveListener(move)
        map.addOnCameraIdleListener(stop)
        onDispose {
            map.removeOnCameraMoveListener(move)
            map.removeOnCameraIdleListener(stop)
        }
    }
    LaunchedEffect(area) {
        delay(700)
        labels=withContext(Dispatchers.IO) { runCatching { references(area) }.getOrDefault(emptyList()) }
    }
    if(moving || labels.isEmpty())return
    val paint=remember {android.graphics.Paint(1).apply {
        isFakeBoldText=true
        textAlign=android.graphics.Paint.Align.CENTER
    }}
    Canvas(Modifier.fillMaxSize()) {
        val used=mutableListOf<android.graphics.RectF>()
        val canvas=drawContext.canvas.nativeCanvas
        val projection=map.projection
        paint.textSize=10*density
        for(label in labels) {
            val p=projection.toScreenLocation(LatLng(label.point.lat,label.point.lon))
            val text="LK "+label.number
            val r=paint.measureText(text)/2+5*density
            val rect=android.graphics.RectF(p.x-r,p.y-10*density,p.x+r,p.y+10*density)
            if(rect.left<0 || rect.top<0 || rect.right>size.width || rect.bottom>size.height ||
                used.any {android.graphics.RectF.intersects(it,rect)})continue
            used.add(rect)
            paint.color=0xffece1bd.toInt()
            canvas.drawRoundRect(rect,4*density,4*density,paint)
            paint.color=0xff14212e.toInt()
            canvas.drawText(text,p.x,p.y+3.5f*density,paint)
        }
    }
    Text("PKP PLK · SILK",Modifier.align(Alignment.BottomEnd).padding(6.dp)
        .background(Color(0xcc0b1217),RoundedCornerShape(6.dp)).padding(4.dp),
        style=MaterialTheme.typography.labelSmall,color=Color.White)
}
