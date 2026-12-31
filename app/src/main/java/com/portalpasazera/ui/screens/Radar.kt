package com.portalpasazera.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.portalpasazera.R
import com.portalpasazera.data.*
import com.portalpasazera.ui.radarHistory
import com.portalpasazera.ui.radarSlot
import java.time.Instant
import kotlin.math.*

internal const val satelliteStyle = """{"version":8,"sources":{"earth":{"type":"raster","tiles":["https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/BlueMarble_ShadedRelief_Bathymetry/default/GoogleMapsCompatible_Level8/{z}/{y}/{x}.jpg"],"tileSize":256,"maxzoom":8,"attribution":"NASA GIBS / Blue Marble"}},"layers":[{"id":"earth","type":"raster","source":"earth"}]}"""

@Composable
internal fun RailOptions(values: List<String>, current: String, reset: Boolean = true, change: (String)->Unit) {
    val touch = com.portalpasazera.ui.rememberTouch()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if(reset) FilterChip(current.isEmpty(), { touch(); change("") }, { Text(stringResource(R.string.common_all)) })
        values.forEach { v -> FilterChip(current == v, { touch(); change(v) }, { Text(v) }) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RadarPanel(close: ()->Unit, pick: (MapSegment)->Unit, standalone: Boolean = false) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = com.portalpasazera.ui.LocalVision.current.prefs
    var history by remember { mutableStateOf<List<Int?>>(emptyList()) }
    var shared by remember { mutableStateOf<List<Pair<Long, Int>>>(emptyList()) }
    var historyHour by remember { mutableLongStateOf(0L) }
    var rows by remember { mutableStateOf<List<MapSegment>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var topTen by remember { mutableStateOf(true) }
    var late by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var sampled by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(revision) {
        try { shared = MapTrips.historySamples() }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { /* Keep local observations and the last valid response. */ }
    }
    val chart = remember(historyHour, history, shared) {
        com.portalpasazera.ui.fillRadarGaps(historyHour, history, shared)
    }
    LaunchedEffect(revision) {
        failed = false
        busy = true
        try {
            val all = MapTrips.radarSnapshot()
            val now = Instant.now()
            rows = all.filter { "_PLK_" in it.train.id && now >= it.departure && now < it.arrival }.distinctBy { it.train.id }
            val hour = now.epochSecond / 3600
            historyHour = hour
            prefs.edit().putString(radarSlot(hour), "$hour:" + rows.orEmpty().size).apply()
            history = radarHistory(hour) { prefs.getString(it, null) }
            code = ""
            try { sampleRadar(context,rows.orEmpty(),now) } catch (e: java.io.IOException) { /* Stats optional */ }
            sampled = now.atZone(RailwayClock.zone).toLocalTime().toString().take(5)
        } catch(e: kotlinx.coroutines.CancellationException) { throw e }
        catch(e: Exception) { failed = true }
        finally { busy = false }
    }
    val content: @Composable () -> Unit = {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = if (standalone) 16.dp else 36.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.radar_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    Text(sampled, style = MaterialTheme.typography.labelLarge)
                    IconButton(enabled = !busy, onClick = { revision++ }) {
                        Icon(Icons.Rounded.Refresh, stringResource(R.string.board_refresh_cd))
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (failed) Text(stringResource(R.string.data_source_offline_message))
            }
            item { ExplorerStats(sampled + busy) }
            val data = rows
            if (data != null) {
                val counts = data.groupingBy { operatorCode(it.train.id) }.eachCount()
                val filtered = data.filter { code.isEmpty() || operatorCode(it.train.id) == code }
                item {
                    Text(stringResource(R.string.radar_sample, data.size))
                    val speeds = filtered.mapNotNull { sectionSpeedKmh(it.path,it.departure,it.arrival) }
                    val avg = if (speeds.isEmpty()) "—" else "≈ " + speeds.average().roundToInt() + " km/h"
                    Text(stringResource(R.string.vision_delayed) + " " + filtered.count { it.train.delayMinutes > 0 } +
                        "    ·    " + stringResource(R.string.vision_avg) + " " + avg, style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(if (chart == history) R.string.vision_day else R.string.radar_shared_day), Modifier.padding(top=14.dp), style = MaterialTheme.typography.labelLarge)
                    val accent = MaterialTheme.colorScheme.primary
                    Canvas(Modifier.fillMaxWidth().padding(vertical=10.dp).height(62.dp)) {
                        val peak = (chart.filterNotNull().maxOrNull() ?: 1).coerceAtLeast(1)
                        val step = size.width/24
                        chart.forEachIndexed { index, n ->
                            val x = step*(index+.5f)
                            drawLine(if(n==null) accent.copy(alpha=.22f) else if(history[index]==null) accent.copy(alpha=.55f) else accent, Offset(x,size.height),
                                Offset(x,size.height - if(n==null) 1.dp.toPx() else maxOf(3.dp.toPx(),size.height*n/peak)),step*.65f)
                        }
                    }
                    Text(stringResource(R.string.vision_missing), style=MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.v2_operators), Modifier.padding(top=12.dp), style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth().padding(vertical=8.dp).height(12.dp)) {
                        counts.forEach { (key,n) ->
                            val tint = Color(railInk("_PLK_" + key + "_").rgb)
                            Box(Modifier.weight(n.toFloat()).fillMaxHeight()
                                .background(tint.copy(alpha=if(code.isEmpty() || code==key) 1f else .25f))
                                .clickable { code = if(code==key) "" else key })
                        }
                    }
                    OperatorChips(counts, code) { code = it }
                    val speed = stringResource(R.string.route_speed)
                    val delay = stringResource(R.string.train_delay)
                    RailOptions(listOf(speed, delay), if(late) delay else speed, false) { late = it == delay }
                }
                val ranking = filtered.mapNotNull { s ->
                    (if(late) s.train.delayMinutes.takeIf { it > 0 } else sectionSpeedKmh(s.path,s.departure,s.arrival))?.let { s to it }
                }.sortedByDescending { it.second }
                if(ranking.isEmpty()) item { Text(stringResource(R.string.v2_empty)) }
                item {
                    FilterChip(topTen,{topTen=!topTen},{Text("Top 10  ·  "+ranking.size)})
                }
                items(if(topTen) ranking.take(10) else ranking) { (s,n) ->
                    ListItem(headlineContent = { Text(s.train.number) },
                        leadingContent = { Box(Modifier.size(12.dp).background(Color(railInk(s.train.id).rgb),CircleShape)) },
                        supportingContent = { Text(s.train.origin.name + " → " + s.train.destination.name) },
                        trailingContent = { Text(if(late) "+$n min" else "≈ $n km/h") }, modifier = Modifier.clickable { pick(s) })
                }
            }
        }
    }
    if (standalone) content() else ModalBottomSheet(onDismissRequest = close,
        content = com.portalpasazera.ui.sheetLanguage { content() })
}

@Composable
internal fun SectionChart(parts: List<MapSegment>, tick: Long, accent: Color, fullRoute: Boolean, stops: List<Stop>) {
    if(parts.isEmpty()) return
    val km = remember(parts) { parts.map { s -> s.path.zipWithNext().sumOf { (a,b) ->
        111.195 * hypot(a.lat-b.lat,(a.lon-b.lon)*cos(Math.toRadians((a.lat+b.lat)/2)))
    } } }
    val speeds = remember(parts) { parts.map { sectionSpeedKmh(it.path,it.departure,it.arrival) ?: 0 } }
    val done = parts.indices.sumOf { i ->
        val s = parts[i]
        km[i] * ((tick-s.departure.epochSecond).toDouble() / (s.arrival.epochSecond-s.departure.epochSecond).coerceAtLeast(1)).coerceIn(0.0,1.0)
    }
    val now = Instant.ofEpochSecond(tick)
    val current = parts.indexOfFirst { now >= it.departure && now < it.arrival }
    val part = parts.getOrNull(current)
    var selected by remember(parts) { mutableIntStateOf(-1) }
    val focus = if (selected >= 0) selected else current
    val heading = part?.let { s -> s.estimate(now)?.let { ((direction(it,s.path)+450)%360).toInt() } }
    Column(Modifier.padding(vertical=12.dp)) {
        Text(stringResource(if (fullRoute) R.string.route_distance_v2 else R.string.sample_distance, done, km.sum()-done))
        if(heading!=null) Text(stringResource(R.string.v2_north, heading)+" · "+operatorCode(part.train.id), color = accent)
        Text(stringResource(R.string.section_average)+" · km/h")
        Canvas(Modifier.fillMaxWidth().height(72.dp).padding(vertical=8.dp).pointerInput(parts) {
            detectTapGestures { point ->
                val index = (point.x / size.width * parts.size).toInt().coerceIn(parts.indices)
                selected = if (selected == index) -1 else index
            }
        }) {
            val width = size.width / speeds.size
            val top = speeds.maxOrNull()?.coerceAtLeast(1) ?: 1
            speeds.forEachIndexed { i,v ->
                val x = width*(i+.5f)
                drawLine(if(i == focus) Color.White else accent.copy(alpha=if(i==current) 1f else .55f),Offset(x,size.height),Offset(x,size.height*(1f-v.toFloat()/top)),min(width*.78f,24.dp.toPx()))
            }
        }
        if(focus in parts.indices) {
            val label = if (fullRoute && stops.size == parts.size+1)
                stops[focus].station.name + " → " + stops[focus+1].station.name
            else parts[focus].train.origin.name + " → " + parts[focus].train.destination.name
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(if(speeds[focus] == 0) "—" else stringResource(R.string.estimated_kmh, speeds[focus]), color = accent)
        }
    }
}

@Composable
internal fun OperatorChips(counts: Map<String, Int>, code: String, onChange: (String) -> Unit) {
    val touch = com.portalpasazera.ui.rememberTouch()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(code.isEmpty(), { touch(); onChange("") }, { Text(stringResource(R.string.common_all)) })
        counts.forEach { (key, n) ->
            FilterChip(code == key, { touch(); onChange(if (key == code) "" else key) },
                label = { Text(if (n > 0) "$key · $n" else key) },
                leadingIcon = { Box(Modifier.size(12.dp).background(Color(railInk("_PLK_" + key + "_").rgb), CircleShape)) })
        }
    }
}

@Composable
internal fun PlateArchive() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("plate_archive",0) }
    var entries by remember { mutableStateOf(prefs.getStringSet("items",emptySet()).orEmpty().toSet()) }
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var rarity by remember { mutableStateOf("—") }
    var price by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var tier by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<String?>(null) }
    val levels = listOf("—","Common","Uncommon","Rare","Epic","Legendary","Historical")
    val labels = stringResource(R.string.v2_plate_tiers).split('|')
    val colors = listOf(Color.Gray,Color.LightGray,Color(0xff32bb87),Color(0xff609fff),
        Color(0xffb792ff),Color(0xffffad44),Color(0xffff6464))
    val listState = rememberLazyListState()
    LaunchedEffect(editing) { if (editing != null) listState.scrollToItem(0) }
    var query by remember { mutableStateOf("") }
    fun reset() {
        name = ""; price = ""; rarity = "—"; source = ""; photo=""; year=""; editing = null
    }
    fun save(items:Set<String>) {
        fun names(records:Set<String>)=records.mapNotNull { record ->
            runCatching { org.json.JSONArray(record).optString(4) }.getOrNull()?.takeIf {
                it.startsWith("rail") && it.endsWith(".jpg") && '/' !in it
            }
        }.toSet()
        val removed=names(entries)-names(items)
        entries = items
        prefs.edit().putStringSet("items",items).apply()
        removed.forEach { java.io.File(context.filesDir,"pictures/"+it).delete() }
    }
    OutlinedButton({show=true},Modifier.fillMaxWidth().padding(horizontal=16.dp)) {
        Text(stringResource(R.string.plates)+" · "+entries.size)
    }
    if(show) AlertDialog(onDismissRequest={show=false},title={Text(stringResource(R.string.plates))},
        text={ LazyColumn(state = listState, verticalArrangement=Arrangement.spacedBy(8.dp)) {
            item {
                HistoricalPlates()
                Text(stringResource(R.string.plate_info))
                OutlinedTextField(name,{name=it},singleLine=true,label={Text(stringResource(R.string.plate_name))})
                RailOptions(labels, labels[levels.indexOf(rarity).coerceAtLeast(0)],false){rarity=levels[labels.indexOf(it)]}
                OutlinedTextField(price,{if(it.matches(Regex("[0-9]{0,6}([.,][0-9]{0,2})?")))price=it},singleLine=true,label={Text(stringResource(R.string.v2_plate_price))})
                OutlinedTextField(source,{source=it.take(600)},maxLines=3,label={Text(stringResource(R.string.v2_plate_source))})
                OutlinedTextField(year,{year=it.filter(Char::isDigit).take(4)},singleLine=true,label={Text(stringResource(R.string.ex_year))})
                PhotoPicker(photo){photo=it}
                Button({
                    val value=price.replace(',','.').toBigDecimalOrNull()
                    val record=org.json.JSONArray().put(name.trim()).put(rarity).put(value?.toPlainString()?:"—").put(source.trim()).put(photo).put(year).toString()
                    save(entries.filterNot { it == editing }.toSet()+record)
                    reset()
                },enabled=name.isNotBlank() && (price.isBlank() || price.replace(',','.').toDoubleOrNull()!=null)){
                    Text(stringResource(if(editing==null) R.string.v2_plate_add else R.string.v2_plate_update))
                }
                if(editing!=null) TextButton({reset()}) { Text(stringResource(R.string.common_cancel)) }
                OutlinedTextField(query,{query=it},singleLine=true,label={Text(stringResource(R.string.map_search))})
                RailOptions(labels,tier){tier=it}
            }
            items(entries.sorted().filter { raw -> raw.contains(query,true) && (tier.isBlank() || runCatching { org.json.JSONArray(raw).optString(1)==levels.getOrNull(labels.indexOf(tier)) }.getOrDefault(false)) }) { raw ->
                val row=remember(raw) { runCatching { org.json.JSONArray(raw) }.getOrNull() } ?: return@items
                val idx=levels.indexOf(row.optString(1)).coerceAtLeast(0)
                ListItem(headlineContent={Text(row.optString(0))},supportingContent={
                    Column {
                        Photo(row.optString(4))
                        if(row.optString(5).isNotBlank()) Text(row.optString(5))
                        Text(labels[idx]+if(row.optString(2)=="—") "" else " · "+row.optString(2)+" PLN")
                        if(row.optString(3).isNotBlank()) Text(row.optString(3))
                    }
                },leadingContent={ Box(Modifier.size(10.dp).background(colors[idx],CircleShape)) },
                    modifier=Modifier.clickable {
                        editing=raw
                        photo=row.optString(4); year=row.optString(5)
                        name=row.optString(0); rarity=levels[idx]
                        price=row.optString(2).takeUnless { it=="—" }.orEmpty()
                        source=row.optString(3)
                    },
                    trailingContent={IconButton({save(entries-raw); if(editing==raw) reset()}){
                        Icon(androidx.compose.material.icons.Icons.Rounded.Delete, stringResource(R.string.saved_remove_cd))
                    }})
            }
        }},confirmButton={TextButton({show=false}){Text(stringResource(R.string.common_back))}})
}
