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
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import com.portalpasazera.RailWallpaper
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape

@Composable
internal fun ExplorerIntro() {
    val v=LocalVision.current
    var started by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(!v.animate) }
    if(started) return
    val phase=remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        phase.animateTo(1f,tween(1050,easing=LinearEasing))
        started=true
    }
    val mint=Color(0xff52e8bb)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha=((1-phase.value)*4).coerceIn(0f,1f) }
        .background(Color(0xff071219)),contentAlignment=Alignment.Center) {
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.express_train),null,Modifier.size(144.dp).graphicsLayer {
                val t=FastOutSlowInEasing.transform((phase.value*2).coerceAtMost(1f))
                translationY=(1-t)*size.height*.32f
                alpha=t
                scaleX=.6f+.4f*t
                scaleY=scaleX
            })
            Text("Portal 4u",color=Color.White,fontWeight=FontWeight.Bold,fontSize=30.sp)
            Text("RAIL PULSE   /   3.0",color=mint,letterSpacing=3.sp,fontSize=11.sp)
            Canvas(Modifier.padding(top=28.dp).size(174.dp,6.dp)) {
                val p=FastOutSlowInEasing.transform((phase.value*1.25f).coerceAtMost(1f))
                drawLine(mint.copy(alpha=.2f),androidx.compose.ui.geometry.Offset.Zero,androidx.compose.ui.geometry.Offset(size.width,0f),2.dp.toPx())
                drawLine(mint,androidx.compose.ui.geometry.Offset.Zero,androidx.compose.ui.geometry.Offset(size.width*p,0f),2.dp.toPx())
                drawCircle(mint,3.dp.toPx(),androidx.compose.ui.geometry.Offset(size.width*p,0f))
            }
        }
    }
}

@Composable
internal fun ExplorerControls() {
    val v=LocalVision.current
    val ctx=LocalContext.current
    val touch=com.portalpasazera.ui.rememberTouch()
    fun error() { Toast.makeText(ctx,R.string.ex_error,Toast.LENGTH_SHORT).show() }
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(stringResource(R.string.ex_motion),Modifier.weight(1f))
        Switch(v.motion=="1",{touch();v.motion=if(it)"1" else "0"})
    }
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(stringResource(R.string.ex_dark),Modifier.weight(1f))
        Switch(v.black=="1",{touch();v.black=if(it)"1" else "0"})
    }
    Text(stringResource(R.string.ex_icon),style=MaterialTheme.typography.labelLarge)
    val icons=listOf("Ocean","Violet","Ember")
    val pm=ctx.packageManager
    fun alias(name:String)=ComponentName(ctx,ctx.packageName+".Launcher"+name)
    var selected by remember { mutableStateOf(icons.firstOrNull {
        pm.getComponentEnabledSetting(alias(it))==PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } ?: icons.first()) }
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        icons.forEachIndexed { index,name ->
            val fill=listOf(Color(0xff103251),Color(0xff512a79),Color(0xff782e20))[index]
            val shape=RoundedCornerShape(18.dp)
            Image(painterResource(R.drawable.express_train),name,Modifier.size(62.dp)
                .background(fill,shape).border(2.dp,if(selected==name)MaterialTheme.colorScheme.primary else Color.Transparent,shape)
                .clickable {
                    if(name!=selected) try {
                        touch()
                        pm.setComponentEnabledSetting(alias(name),PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP)
                        icons.filter { it!=name }.forEach { other ->
                            pm.setComponentEnabledSetting(alias(other),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP)
                        }
                        selected=name
                    } catch(_:RuntimeException){error()}
                })
        }
    }
    OutlinedButton(onClick={
        try {
            ctx.startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(ctx,RailWallpaper::class.java)))
        } catch (_:RuntimeException) { error() }
    }) { Text(stringResource(R.string.ex_wall)) }
}