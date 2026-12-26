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
import org.json.JSONObject
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore

internal fun inside(point:MapPoint, ring:List<MapPoint>):Boolean {
    var a = ring.lastOrNull() ?: return false
    var odd=false
    for (b in ring) {
        if ((a.lat>point.lat)!=(b.lat>point.lat) &&
            point.lon < (b.lon-a.lon)*(point.lat-a.lat)/(b.lat-a.lat)+a.lon) odd=!odd
        a=b
    }
    return odd
}

private class Region(val name:String,val ring:List<MapPoint>) {
    val west=ring.minOf { it.lon }
    val east=ring.maxOf { it.lon }
    val south=ring.minOf { it.lat }
    val north=ring.maxOf { it.lat }
    fun contains(pt:MapPoint) = pt.lon in west..east && pt.lat in south..north && inside(pt,ring)
}

private fun regions(context:android.content.Context):List<Region> {
    val json=JSONObject(context.assets.open("regions22.json").bufferedReader().use { it.readText() })
    return json.keys().asSequence().map { key ->
        val arr=json.getJSONArray(key)
        Region(key,List(arr.length()){ i ->
            val p=arr.getJSONArray(i)
            MapPoint(p.getDouble(1),p.getDouble(0))
        })
    }.toList()
}

private fun JSONObject.increment(key:String, by:Int=1) { put(key,optInt(key)+by) }
private fun JSONObject.group(key:String) = optJSONObject(key) ?: JSONObject().also { put(key,it) }
private fun JSONObject.ranking() = keys().asSequence().map { it to optInt(it) }.sortedByDescending { it.second }.toList()

// Aggregate successful national snapshots only. No viewport counts or inferred missing days.
internal suspend fun sampleRadar(context:android.content.Context, rows:List<MapSegment>, now:Instant) =
    withContext(Dispatchers.IO) {
        val prefs=context.getSharedPreferences("explorer_radar",0)
        val day=now.atZone(RailwayClock.zone).toLocalDate()
        val key=day.toString()
        val data=JSONObject(prefs.getString(key,"{}") ?: "{}")
        if (now.epochSecond - data.optLong("last") < 60) return@withContext
        val regions=regions(context)
        data.put("last",now.epochSecond)
        data.increment("samples")
        data.increment("total",rows.size)
        for (row in rows) {
            val t=row.train
            val code=operatorCode(t.id)
            data.group("operators").increment(code)
            if(t.delayMinutes==0) data.group("ok").increment(code)
            val speed=sectionSpeedKmh(row.path,row.departure,row.arrival) ?: 0
            if(speed>data.optInt("speed")) data.put("speed",speed).put("fast",t.number)
            if(t.delayMinutes>data.optInt("delay")) data.put("delay",t.delayMinutes).put("late",t.number)
            val pt=row.estimate(now) ?: continue
            regions.firstOrNull { it.contains(pt) }?.let { data.group("region").increment(it.name) }
        }
        val editor=prefs.edit().putString(key,data.toString())
        prefs.all.keys.filter { it < day.minusDays(61).toString() }.forEach { editor.remove(it) }
        editor.apply()
    }

@Composable
internal fun ExplorerStats(revision:String) {
    val context=LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    val today=RailwayClock.today()
    val days=remember(revision,today) {
        context.getSharedPreferences("explorer_radar",0).all.mapValues {
            runCatching { JSONObject(it.value.toString()) }.getOrDefault(JSONObject())
        }
    }
    val current=days[today.toString()]
    val accent=MaterialTheme.colorScheme.primary
    Surface(Modifier.fillMaxWidth().padding(vertical=10.dp),shape=RoundedCornerShape(20.dp),
        color=MaterialTheme.colorScheme.primaryContainer) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth().clickable { expanded=!expanded },verticalAlignment=Alignment.CenterVertically) {
                Text("Radar+   ·   Rail Wrapped", Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                Icon(Icons.Rounded.ExpandMore,stringResource(R.string.vision_controls))
            }
            if(current!=null) {
                Text(stringResource(R.string.ex_fast)+"   "+current.optString("fast","—")+
                    if(current.has("fast")) "  ≈ "+current.optInt("speed")+" km/h" else "")
                Text(stringResource(R.string.ex_late)+"   "+current.optString("late","—")+
                    if(current.has("late")) "  +"+current.optInt("delay")+" min" else "")
            }
            androidx.compose.animation.AnimatedVisibility(expanded) {
                Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text(stringResource(R.string.ex_scope),style=MaterialTheme.typography.bodySmall)
                    val week=(6 downTo 0).map { today.minusDays(it.toLong()) }
                    val means=week.map { date -> days[date.toString()]?.let { it.optInt("total")/max(1,it.optInt("samples")) } }
                    val peak=max(1,means.filterNotNull().maxOrNull() ?: 1)
                    val yesterday=days[today.minusDays(1).toString()]
                    fun average(snapshot:JSONObject?) = snapshot?.takeIf { it.optInt("samples")>0 }
                        ?.let { (it.optDouble("total")/it.optInt("samples")).roundToInt().toString() } ?: "—"
                    Text(stringResource(R.string.pulse_compare,average(current),average(yesterday)))
                    Text(stringResource(R.string.ex_week))
                    Row(verticalAlignment=Alignment.Bottom) {
                        week.forEachIndexed { i,date ->
                            val n=means[i]
                            val growth = remember { androidx.compose.animation.core.Animatable(0f) }
                            val animate=LocalVision.current.animate
                            LaunchedEffect(n,animate,peak) {
                                val target = (n ?: 0).toFloat()/peak
                                if(animate) growth.animateTo(target,androidx.compose.animation.core.tween(400,delayMillis=i*36))
                                else growth.snapTo(target)
                            }
                            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                                Text(n?.toString() ?: "—",style=MaterialTheme.typography.labelSmall)
                                Box(Modifier.width(14.dp).height((2+58*growth.value).dp).background(if(n==null) Color.Gray else accent,RoundedCornerShape(5.dp)))
                                Text(date.dayOfMonth.toString(),style=MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    val months=days.keys.map { it.take(7) }.distinct().sortedDescending()
                    var selected by remember(months) { mutableStateOf(months.firstOrNull().orEmpty()) }
                    if(months.isNotEmpty()) {
                        Text("Rail Wrapped",style=MaterialTheme.typography.titleMedium)
                        RailOptions(months,selected,false){selected=it}
                        val period=days.filterKeys { it.startsWith(selected) }.values
                        fun total(key:String):Map<String,Int> = period.flatMap { it.group(key).ranking() }
                            .groupBy { it.first }.mapValues { e -> e.value.sumOf { it.second } }
                        val ops=total("operators")
                        val ok=total("ok")
                        Text(stringResource(R.string.ex_samples)+"  "+period.sumOf { it.optInt("samples") }+
                            "   ·   "+ops.values.sum()+" ×")
                        Text(stringResource(R.string.ex_rank),style=MaterialTheme.typography.titleSmall)
                        ops.map { (k,n) -> Triple(k,(ok[k] ?: 0)*100.0/n,n) }.sortedByDescending { it.second }.forEach { (k,p,n) ->
                            Text(k+"   "+p.roundToInt()+"%   ·   "+n)
                            LinearProgressIndicator(progress={p.toFloat()/100},modifier=Modifier.fillMaxWidth())
                        }
                        Text(stringResource(R.string.ex_region),style=MaterialTheme.typography.titleSmall)
                        total("region").entries.sortedByDescending { it.value }.forEach { (k,n) ->
                            Text(k.replaceFirstChar { it.uppercase() }+"   ·   "+n)
                        }
                        Text("Natural Earth · 1:10m",style=MaterialTheme.typography.labelSmall)
                    } else Text(stringResource(R.string.vision_missing))
                }
            }
        }
    }
}
