package com.portalpasazera.ui.components

import android.os.Build

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRailway
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.portalpasazera.ui.prism
import com.portalpasazera.ui.animatedTint
import com.portalpasazera.ui.facets
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.portalpasazera.R
import com.portalpasazera.data.AlertType
import com.portalpasazera.data.DataSourceStatus
import com.portalpasazera.data.LiveAlert
import com.portalpasazera.data.RarityTier
import com.portalpasazera.data.ServiceStatus
import com.portalpasazera.data.TrainCategory
import com.portalpasazera.ui.theme.PortalTheme
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild as hazeEffect
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun LocalTime.fmt(): String = format(timeFmt)

/** Lining tabular figures, so times line up perfectly in lists. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** Localized travel duration, e.g. "2h 15m" / "2 ч 15 мин". */
@Composable
fun durationText(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) {
        stringResource(R.string.duration_hours_minutes, hours, rest)
    } else {
        stringResource(R.string.duration_minutes, rest)
    }
}

@Composable
fun StatusPill(status: ServiceStatus, delayMinutes: Int, modifier: Modifier = Modifier) {
    val s = PortalTheme.status
    val label = when (status) {
        ServiceStatus.ON_TIME -> stringResource(R.string.status_on_time)
        ServiceStatus.DELAYED -> stringResource(R.string.delay_plus_min, delayMinutes)
        ServiceStatus.CANCELLED -> stringResource(R.string.status_cancelled)
        ServiceStatus.BOARDING -> stringResource(R.string.status_boarding)
        ServiceStatus.DEPARTED -> stringResource(R.string.status_departed)
        ServiceStatus.ARRIVED -> stringResource(R.string.status_arrived)
        ServiceStatus.DEPARTED_DELAYED -> stringResource(R.string.status_departed_delayed, delayMinutes)
        ServiceStatus.ARRIVED_DELAYED -> stringResource(R.string.status_arrived_delayed, delayMinutes)
    }
    val fg = when (status) {
        ServiceStatus.ON_TIME -> s.onTime
        ServiceStatus.DELAYED -> s.delay
        ServiceStatus.CANCELLED -> s.cancelled
        ServiceStatus.BOARDING -> s.boarding
        ServiceStatus.DEPARTED, ServiceStatus.ARRIVED -> s.muted
        ServiceStatus.DEPARTED_DELAYED, ServiceStatus.ARRIVED_DELAYED -> s.delay
    }
    val bg = when (status) {
        ServiceStatus.ON_TIME -> s.onTimeBg
        ServiceStatus.DELAYED -> s.delayBg
        ServiceStatus.CANCELLED -> s.cancelledBg
        ServiceStatus.BOARDING -> s.boardingBg
        ServiceStatus.DEPARTED, ServiceStatus.ARRIVED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ServiceStatus.DEPARTED_DELAYED, ServiceStatus.ARRIVED_DELAYED -> s.delayBg
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(0.8.dp, fg.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun DataSourceBadge(status: DataSourceStatus, modifier: Modifier = Modifier) {
    val s = PortalTheme.status
    val label = when (status) {
        DataSourceStatus.LIVE -> stringResource(R.string.data_source_live)
        DataSourceStatus.CACHE -> stringResource(R.string.data_source_cache)
        DataSourceStatus.OFFLINE -> stringResource(R.string.data_source_offline)
        DataSourceStatus.NO_SOURCE -> stringResource(R.string.data_source_no_source)
    }
    val fg = when (status) {
        DataSourceStatus.LIVE -> s.onTime
        DataSourceStatus.CACHE -> s.delay
        DataSourceStatus.OFFLINE -> s.cancelled
        DataSourceStatus.NO_SOURCE -> s.muted
    }
    val bg = when (status) {
        DataSourceStatus.LIVE -> s.onTimeBg
        DataSourceStatus.CACHE -> s.delayBg
        DataSourceStatus.OFFLINE -> s.cancelledBg
        DataSourceStatus.NO_SOURCE -> MaterialTheme.colorScheme.surfaceVariant
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(0.8.dp, fg.copy(alpha = 0.3f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(fg)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun RarityBadge(tier: RarityTier, modifier: Modifier = Modifier) {
    val c = PortalTheme.rarity
    val fg = when (tier) {
        RarityTier.COMMON -> c.common
        RarityTier.UNCOMMON -> c.uncommon
        RarityTier.RARE -> c.rare
        RarityTier.LEGENDARY -> c.legendary
    }
    val bg = when (tier) {
        RarityTier.COMMON -> c.commonBg
        RarityTier.UNCOMMON -> c.uncommonBg
        RarityTier.RARE -> c.rareBg
        RarityTier.LEGENDARY -> c.legendaryBg
    }
    val label = when (tier) {
        RarityTier.COMMON -> stringResource(R.string.rarity_common)
        RarityTier.UNCOMMON -> stringResource(R.string.rarity_uncommon)
        RarityTier.RARE -> stringResource(R.string.rarity_rare)
        RarityTier.LEGENDARY -> stringResource(R.string.rarity_legendary)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(fg)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
fun PlatformBadge(platform: String, changed: Boolean, modifier: Modifier = Modifier) {
    val s = PortalTheme.status
    val borderColor = if (changed) s.delay else MaterialTheme.colorScheme.outline
    val bg = if (changed) s.delayBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(0.8.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.platform_short),
            style = MaterialTheme.typography.labelSmall,
            color = if (changed) s.delay else MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.8.sp
        )
        Text(
            text = platform,
            style = MaterialTheme.typography.titleLarge.tabular(),
            fontWeight = FontWeight.Bold,
            color = if (changed) s.delay else MaterialTheme.colorScheme.onSurface
        )
    }
}

/** "Pl. 2 · track 1" (or just the part that is known). */
@Composable
fun platformTrackLabel(platform: String, track: String?): String? {
    val platformText = platform.trim()
    val trackText = track?.trim().orEmpty()
    return when {
        platformText.isNotEmpty() && trackText.isNotEmpty() ->
            stringResource(R.string.platform_track_short, platformText, trackText)
        platformText.isNotEmpty() -> stringResource(R.string.platform_prefix_short, platformText)
        trackText.isNotEmpty() -> stringResource(R.string.track_prefix_short, trackText)
        else -> null
    }
}

@Composable
fun TimePair(
    scheduled: LocalTime,
    actual: LocalTime,
    delayMinutes: Int,
    status: ServiceStatus,
    large: Boolean = false
) {
    val s = PortalTheme.status
    val actualColor = when (status) {
        ServiceStatus.ON_TIME, ServiceStatus.BOARDING -> MaterialTheme.colorScheme.onSurface
        ServiceStatus.DELAYED -> s.delay
        ServiceStatus.CANCELLED -> s.cancelled
        ServiceStatus.DEPARTED, ServiceStatus.ARRIVED -> s.muted
        ServiceStatus.DEPARTED_DELAYED, ServiceStatus.ARRIVED_DELAYED -> s.delay
    }
    val style = (if (large) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge).tabular()
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = actual.fmt(),
            style = style,
            fontWeight = FontWeight.Bold,
            color = actualColor,
            textDecoration = if (status == ServiceStatus.CANCELLED) TextDecoration.LineThrough else null
        )
        if (delayMinutes > 0 || status == ServiceStatus.CANCELLED) {
            Text(
                text = scheduled.fmt(),
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough
            )
        }
    }
}

@Composable
fun TrainCategoryBadge(category: TrainCategory) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = category.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
fun AlertBanner(alert: LiveAlert, onDismiss: () -> Unit) {
    val s = PortalTheme.status
    val (icon, fg, bg) = when (alert.type) {
        AlertType.PLATFORM_CHANGE -> Triple(Icons.Rounded.NotificationsActive, s.delay, s.delayBg)
        AlertType.DELAY -> Triple(Icons.Rounded.AccessTime, s.delay, s.delayBg)
        AlertType.CANCELLATION -> Triple(Icons.Rounded.Cancel, s.cancelled, s.cancelledBg)
        AlertType.INFO -> Triple(Icons.Rounded.CheckCircle, s.onTime, s.onTimeBg)
    }
    val title = when (alert.type) {
        AlertType.PLATFORM_CHANGE -> stringResource(R.string.alert_platform_change_title)
        AlertType.DELAY -> stringResource(R.string.alert_delay_title)
        AlertType.CANCELLATION -> stringResource(R.string.alert_cancellation_title)
        AlertType.INFO -> stringResource(R.string.alert_info_title)
    }
    val message = when (alert.type) {
        AlertType.PLATFORM_CHANGE -> stringResource(
            R.string.alert_platform_change_message,
            alert.trainLabel,
            alert.platformTo ?: "-",
            alert.platformFrom ?: "-"
        )
        AlertType.DELAY -> stringResource(R.string.alert_delay_message, alert.trainLabel, alert.delayMinutes)
        AlertType.CANCELLATION -> stringResource(R.string.alert_cancellation_message, alert.trainLabel)
        AlertType.INFO -> alert.trainLabel
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = fg, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.common_dismiss),
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss)
                    .padding(4.dp)
            )
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.DirectionsRailway, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (action != null) action()
    }
}

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.portalHaze(state: HazeState?, radius: androidx.compose.ui.unit.Dp = 22.dp,
    tint: Color = Color(0xFF13191E)): Modifier {
    val v = com.portalpasazera.ui.LocalVision.current
    if (state == null || !GlassEffects.canBlur() || v.eco) return background(tint)
    return try {
        hazeEffect(state = state, style = HazeStyle(
            backgroundColor = if (tint.red > 0.65f) Color(0xFFF4F6FA) else Color(0xFF0B0F12),
            blurRadius = radius * (v.blur.toFloat()/22f),
            noiseFactor = 0.04f,
            tints = listOf(HazeTint(tint.copy(alpha = v.opacity.toFloat()/100f))),
            fallbackTint = HazeTint(tint)
        ))
    } catch (_: RuntimeException) {
        GlassEffects.blurEnabled = false
        background(tint)
    }
}

/**
 * Guards the blur pipeline. Haze uses RenderEffect on Android 12+; when the
 * device cannot render it we drop back to the matte glass surface instead of
 * risking a native crash.
 */
object GlassEffects {
    @Volatile
    var blurEnabled: Boolean = true

    fun canBlur(): Boolean = blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /**
     * The AGSL specular-rim shader stays available but is off: the minimal
     * design draws its own 1.dp sheen and never over-brightens the surface.
     */
    const val RIM_ENABLED = false

    fun rimEnabled(): Boolean = RIM_ENABLED
}

/**
 * Ambient mesh-glow background: pearl white with icy blue/indigo orbs in the
 * light theme, graphite black with sapphire/emerald orbs in OLED dark.
 * It also hosts the Haze source that glass cards sample for real frosted blur.
 */
@Composable
fun PortalBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isGlass = PortalTheme.isGlass
    val dark = PortalTheme.isDark
    val vision = com.portalpasazera.ui.LocalVision.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(lifecycle, isGlass, vision.animate) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                context.getSystemService(android.hardware.SensorManager::class.java)?.let(GlassLight::start)
            }
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) GlassLight.stop()
        }
        if (isGlass && vision.animate && GlassEffects.canBlur()) lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); GlassLight.stop() }
    }
    val ruleColor = MaterialTheme.colorScheme.outlineVariant
    val base = MaterialTheme.colorScheme.background
    val palette = vision.prism()
    val obsidian = (dark && vision.black=="1") || (isGlass && vision.style=="Obsidian")
    val intensity = if(dark) .235f else .19f
    val orbA by animatedTint(palette.a.copy(alpha=intensity))
    val orbB by animatedTint(palette.b.copy(alpha=intensity))
    val orbC by animatedTint(palette.c.copy(alpha=intensity*.7f))
    val hazeState = remember { HazeState() }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isGlass && !vision.eco && GlassEffects.canBlur()) Modifier.haze(hazeState) else Modifier)
                .drawBehind {
                    drawRect(base)
                    if (obsidian) return@drawBehind
                    if (!isGlass) {
                        drawLine(ruleColor, Offset(0f, 0f), Offset(size.width, 0f), 1f)
                        return@drawBehind
                    }
                    drawAmbientOrb(orbA, centerX = 0.86f, centerY = 0.11f, radiusFactor = 0.95f)
                    drawAmbientOrb(orbB, centerX = 0.05f, centerY = 0.45f, radiusFactor = 0.85f)
                    drawAmbientOrb(orbC, centerX = 0.45f, centerY = 0.70f, radiusFactor = 0.75f)
                    facets(orbA,orbB,orbC,if(vision.animate) GlassLight.direction.first else 0f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to if (dark) Color.White.copy(alpha = 0.0f) else Color.White.copy(alpha = 0.22f),
                            0.45f to Color.Transparent
                        )
                    )
                    drawRect(Brush.verticalGradient(
                        0.80f to Color.Transparent,
                        1f to base
                    ))
                }
        )
        CompositionLocalProvider(LocalHazeState provides if (isGlass && !vision.eco && GlassEffects.canBlur()) hazeState else null) {
            content()
        }
    }
}

private fun DrawScope.drawAmbientOrb(
    color: Color,
    centerX: Float,
    centerY: Float,
    radiusFactor: Float
) {
    if (size.minDimension <= 0f) return
    val radius = size.minDimension * radiusFactor
    if (radius <= 0f || !radius.isFinite()) return
    val center = Offset(size.width * centerX, size.height * centerY)
    drawCircle(
        brush = Brush.radialGradient(
            0f to color,
            0.55f to color.copy(alpha = color.alpha * 0.45f),
            1f to Color.Transparent,
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/**
 * Card that follows the selected design style.
 *
 * Liquid Glass renders a multi-layer surface: frosted blur (Haze, Android 12+,
 * matte fallback below), a vertical refraction gradient, a specular gradient
 * border and layered soft shadows. Classic renders the original Material 3 card.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalHazeApi::class)
@Composable
fun PortalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(Grid.radius),
    tint: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    subdued: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    if (!PortalTheme.isGlass) {
        val classicShape = RoundedCornerShape(10.dp)
        val colors = CardDefaults.cardColors(
            containerColor = tint ?: scheme.surface,
            contentColor = contentColor
        )
        val elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        if (onClick != null) {
            Card(
                onClick = onClick,
                modifier = modifier.border(0.75.dp, scheme.outlineVariant, classicShape),
                shape = classicShape,
                colors = colors,
                elevation = elevation,
                content = content
            )
        } else {
            Card(
                modifier = modifier.border(0.75.dp, scheme.outlineVariant, classicShape),
                shape = classicShape,
                colors = colors,
                elevation = elevation,
                content = content
            )
        }
        return
    }

    val dark = PortalTheme.isDark
    val hazeState = LocalHazeState.current
    val vision = com.portalpasazera.ui.LocalVision.current
    val prism = vision.prism()
    val neutral = vision.style=="Obsidian" || (dark && vision.black=="1")
    val surface by animatedTint(tint ?: when {
        dark && vision.black=="1" -> Color.Black
        neutral -> if(dark) Color(0xFF19222B) else Color.White
        dark -> androidx.compose.ui.graphics.lerp(Color(0xFF111C26),prism.b,.095f)
        else -> androidx.compose.ui.graphics.lerp(Color.White,prism.a,.075f)
    })
    val edge = if(dark) Color.White else Color(0xff344962)
    val shine = if(subdued) .11f else if(dark) .21f else .14f
    val border = remember(dark,subdued,prism) { Brush.linearGradient(
        0f to edge.copy(alpha=shine), .34f to edge.copy(alpha=.04f),
        .67f to prism.a.copy(alpha=.1f), 1f to edge.copy(alpha=shine*.78f)
    ) }
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed = source.collectIsPressedAsState()
    val pressure = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed.value && vision.animate) 1f else 0f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio=.68f, stiffness=650f),
        label = "glass press"
    )
    val clickModifier = if (onClick != null) Modifier.clickable(source, indication=null, onClick=onClick) else Modifier
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        androidx.compose.foundation.layout.Box(
            modifier.graphicsLayer {
                scaleX = 1f - .018f * pressure.value
                scaleY = 1f - .035f * pressure.value
            }.clip(shape).border(0.5.dp, border, shape).then(clickModifier)
        ) {
            Box(Modifier.matchParentSize().refractedGlass(pressure=pressure).portalHaze(hazeState, tint = surface))
            Column(content = content)
        }
    }
}
