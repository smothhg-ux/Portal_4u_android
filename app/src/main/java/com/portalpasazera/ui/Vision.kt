package com.portalpasazera.ui

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.portalpasazera.R
import com.portalpasazera.data.*
import com.portalpasazera.ui.components.PortalCard
import com.portalpasazera.ui.screens.RailOptions

class Vision(context: Context) {
    val prefs = context.getSharedPreferences("rail_vision",0)
    private fun option(key:String, initial:String) = object : kotlin.properties.ReadWriteProperty<Any?,String> {
        private val state = mutableStateOf(prefs.getString(key,initial) ?: initial)
        override fun getValue(thisRef:Any?,property:kotlin.reflect.KProperty<*>) = state.value
        override fun setValue(thisRef:Any?,property:kotlin.reflect.KProperty<*>,v:String) { state.value=v; prefs.edit().putString(key,v).apply() }
    }
    var start by option("start","live-map")
    var style by option("glass","Crystal")
    var hex by option("hex","")
    var central by option("center","radar")
    var power by option("power","0")
    var feedback by option("feedback","1")
    var labels by option("labels","1")
    var heat by option("heat","0")
    var marker by option("marker","1")
    var facets by option("facets","68")
    var blur by option("blur","22")
    var opacity by option("opacity","46")
    var intro by option("intro","")
    var motion by option("motion","1")
    var black by option("black","0")
    var lines by option("lines","0")
    val animate get() = motion=="1" && !eco
    val eco get() = power=="1"
    fun accent(dark:Boolean):Color? {
        if(!hex.matches(Regex("[0-9a-fA-F]{6}")))return null
        val raw = Color(android.graphics.Color.parseColor("#"+hex))
        val target = if(dark) Color.White else Color.Black
        for(i in 0..10){
            val color = target.copy(alpha=i/10f).compositeOver(raw)
            if(if(dark) color.luminance()>=.36f else color.luminance()<=.14f)return color
        }
        return target
    }
}
val LocalVision = staticCompositionLocalOf<Vision> { error("Vision unavailable") }

@Composable
fun VisionRoot(content:@Composable ()->Unit){
    val ctx = LocalContext.current
    val v = remember { Vision(ctx.applicationContext) }
    val base = LocalHapticFeedback.current
    val feedback = remember(base, v) { PortalHaptics(ctx.applicationContext, v, base) }
    CompositionLocalProvider(LocalVision provides v, LocalHapticFeedback provides feedback, content=content)
}

@Composable
fun VisionControls(settings:SettingsRepository, glass:Boolean){
    val v=LocalVision.current
    val touch = rememberTouch()
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    PortalCard(Modifier.padding(horizontal=16.dp)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Rail Vision", style=MaterialTheme.typography.titleLarge)
            val classic = stringResource(R.string.settings_design_classic)
            PrismChooser(classic, if (glass) v.style else classic) { style ->
                touch()
                if (style != classic) v.style = style
                settings.setDesignStyle(if (style == classic) DesignStyle.CLASSIC else DesignStyle.LIQUID_GLASS)
            }
            if (glass) {
                Text(stringResource(R.string.prism_edges)+" · "+v.facets+"%",style=MaterialTheme.typography.labelLarge)
                Slider(v.facets.toFloat(), { v.facets=it.toInt().toString() }, valueRange=0f..100f)
            }
            Text(stringResource(R.string.vision_haptic), style = MaterialTheme.typography.labelLarge)
            val levels = stringResource(R.string.vision_levels).split('|')
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                levels.forEachIndexed { index, label ->
                    FilterChip(
                        selected = v.feedback == index.toString(),
                        onClick = {
                            v.feedback = index.toString()
                            touch()
                        },
                        label = { Text(label) }
                    )
                }
            }
            TextButton({touch(); expanded=!expanded}){Text(stringResource(R.string.vision_controls)+if(expanded)"  −" else "  +")}
            androidx.compose.animation.AnimatedVisibility(visible=expanded,
                enter=if(v.animate) androidx.compose.animation.expandVertically()+androidx.compose.animation.fadeIn() else androidx.compose.animation.EnterTransition.None,
                exit=if(v.animate) androidx.compose.animation.shrinkVertically()+androidx.compose.animation.fadeOut() else androidx.compose.animation.ExitTransition.None) {
                Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                com.portalpasazera.ui.screens.ExplorerControls()
                if(glass){
                    Text(stringResource(R.string.vision_blur)+" · "+v.blur+" dp")
                    Slider(v.blur.toFloat(),{v.blur=it.toInt().toString()},valueRange=6f..36f)
                    Text(stringResource(R.string.vision_opacity)+" · "+v.opacity+"%")
                    Slider(v.opacity.toFloat(),{v.opacity=it.toInt().toString()},valueRange=20f..88f)
                }
                var input by remember(v.hex) { mutableStateOf(v.hex) }
                OutlinedTextField(input,{input=it.trimStart('#').filter { c->c.digitToIntOrNull(16)!=null }.take(6).uppercase()},
                    label={Text("#RRGGBB")},singleLine=true,trailingIcon={
                        TextButton({touch(); v.hex=input},enabled=input.length==6 || input.isEmpty()){Text("OK")}
                    })
                Text(stringResource(R.string.vision_start))
                val destinations=listOf("live-map","board","radar","favorites","planner")
                val labels=listOf(R.string.nav_live_map,R.string.nav_board,R.string.vision_radar,R.string.vision_collection,R.string.nav_planner).map {stringResource(it)}
                RailOptions(labels,labels[destinations.indexOf(v.start).coerceAtLeast(0)],false){v.start=destinations[labels.indexOf(it)]}
                Text(stringResource(R.string.vision_center))
                RailOptions(listOf(labels[2],labels[4]),if(v.central=="radar")labels[2] else labels[4],false){v.central=if(it==labels[2])"radar" else "planner"}
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(stringResource(R.string.vision_eco),Modifier.weight(1f))
                    Switch(v.eco,{touch(); v.power=if(it)"1" else "0"})
                }
                }
            }
        }
    }
}

@Composable
fun WhatsNew(){
    val v=LocalVision.current
    if(v.intro=="2.2.0")return
    fun close(){v.intro="2.2.0"}
    AlertDialog(onDismissRequest={close()},title={Text("Portal 4u  ·  2.2")},text={
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("Rail Explorer",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.ex_news))
        }
    },confirmButton={TextButton({close()}){Text(stringResource(R.string.common_ok))}})
}
