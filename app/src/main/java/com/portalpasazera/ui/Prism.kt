package com.portalpasazera.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.portalpasazera.ui.theme.PortalTheme

internal data class Prism(val name: String, val a: Color, val b: Color, val c: Color)

internal val prisms = listOf(
    Prism("Crystal", Color(0xff83c7f7), Color(0xff48ddc4), Color(0xffd8ebff)),
    Prism("Obsidian", Color(0xffa4acbe), Color(0xff343849), Color(0xff050609)),
    Prism("Emerald", Color(0xff52ecad), Color(0xff006456), Color(0xffb1ffac)),
    Prism("Opal", Color(0xfff5a9cd), Color(0xff72dfdd), Color(0xffb896ff)),
    Prism("Citrine", Color(0xffffdc65), Color(0xffee832e), Color(0xfffff1cd))
)

internal fun paletteFor(style: String): Prism {
    val name = when (style) {
        "Black Diamond", "Titanium" -> "Obsidian"
        "Aurora", "Lagoon" -> "Emerald"
        "Golden Hour", "Sunset" -> "Citrine"
        "Amethyst", "Holographic", "Nebula", "Cherry" -> "Opal"
        else -> style
    }
    return prisms.firstOrNull { it.name == name } ?: prisms.first()
}

internal fun Vision.prism() = paletteFor(style)

@Composable
internal fun animatedTint(target: Color): State<Color> = animateColorAsState(
    target, if (LocalVision.current.animate) tween(440) else snap(), label = "Glass tint"
)

@Composable
internal fun PrismChooser(classic: String, selected: String, choose: (String) -> Unit) {
    val animate = LocalVision.current.animate
    val choices = prisms + Prism(classic,Color.Gray,Color.DarkGray,Color.LightGray)
    val scheme = MaterialTheme.colorScheme
    choices.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { prism ->
                val active = selected == prism.name
                val amount by animateFloatAsState(if (active) 1f else 0f,
                    if (animate) spring(.68f,470f) else snap(), label="Theme selection")
                val shape = RoundedCornerShape(16.dp)
                val color = if (PortalTheme.isDark) prism.a else prism.b
                Row(Modifier.weight(1f).heightIn(min=48.dp)
                    .background(color.copy(alpha=.05f+.15f*amount.coerceIn(0f,1f)),shape)
                    .border(1.dp, if(active) scheme.primary else scheme.onSurface.copy(alpha=.13f),shape)
                    .clip(shape).selectable(active, role=Role.RadioButton) { choose(prism.name) }
                    .padding(horizontal=8.dp, vertical=8.dp),
                    verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Canvas(Modifier.size(24.dp).graphicsLayer {
                        rotationZ=amount*65f
                        scaleX=1f+.12f*amount
                        scaleY=scaleX
                    }) {
                        drawCircle(Brush.linearGradient(listOf(prism.a,prism.b,prism.c)))
                        if(prism.name!=classic) {
                            drawCircle(Brush.radialGradient(listOf(Color.White.copy(.9f),Color.Transparent),
                                Offset(size.width*.32f,size.height*.21f),size.width*.44f))
                            drawArc(Color.White.copy(.65f),30f,78f,false,Offset(2.dp.toPx(),2.dp.toPx()),
                                size*.83f,style=androidx.compose.ui.graphics.drawscope.Stroke(.8.dp.toPx()))
                        }
                    }
                    Text(prism.name,style=MaterialTheme.typography.labelMedium,
                        color=scheme.onSurface,maxLines=2,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// Faceted bands sit behind Haze. Only redraw when the style or phone angle changes.
internal fun DrawScope.facets(a:Color,b:Color,c:Color,tilt:Float) {
    val w=size.width
    val h=size.height
    val shift=tilt*.085f*w
    for(i in 0..2) {
        val y=h*(.16f+i*.29f)+shift*(i-1)
        val tint=when(i){0->a;1->b;else->c}
        val path=Path().apply {
            moveTo(-.1f*w,y+.23f*w)
            cubicTo(.26f*w,y+.46f*w,.64f*w,y-.36f*w,1.1f*w,y-.13f*w)
            lineTo(1.1f*w,y+.05f*w)
            cubicTo(.73f*w,y-.32f*w,.42f*w,y+.59f*w,-.1f*w,y+.25f*w)
            close()
        }
        drawPath(path,Brush.linearGradient(listOf(tint.copy(.015f),tint.copy(.115f),tint.copy(.015f)),
            Offset(0f,y),Offset(w,y+.2f*w)))
        drawPath(path,Brush.horizontalGradient(listOf(Color.Transparent,tint.copy(.23f),Color.Transparent)),
            style=androidx.compose.ui.graphics.drawscope.Stroke(.7.dp.toPx()))
    }
}

@Composable
internal fun Modifier.boardEntrance(index:Int):Modifier {
    if(!LocalVision.current.animate || index>6)return this
    val progress=remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f,tween(290,delayMillis=index*32,easing=LinearOutSlowInEasing))
    }
    return graphicsLayer {
        alpha=.35f+.65f*progress.value
        translationY=(1-progress.value)*15.dp.toPx()
        scaleX=.975f+.025f*progress.value
        scaleY=scaleX
    }
}
