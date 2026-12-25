package com.portalpasazera.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import com.portalpasazera.data.DesignStyle
import com.portalpasazera.data.AccentColor

fun AccentColor.swatch(): Color = when (this) {
    AccentColor.CYAN -> Color(0xFF55D8F5)
    AccentColor.GREEN -> Color(0xFF42D6A4)
    AccentColor.VIOLET -> Color(0xFFB99AFF)
    AccentColor.BLUE -> Color(0xFF83ADFF)
    AccentColor.AMBER -> Color(0xFFFFC45C)
    AccentColor.ROSE -> Color(0xFFFF91B6)
}

private fun AccentColor.onLight(): Color = when (this) {
    AccentColor.CYAN -> Color(0xFF00677D)
    AccentColor.GREEN -> Color(0xFF006B4E)
    AccentColor.VIOLET -> Color(0xFF6540AC)
    AccentColor.BLUE -> Color(0xFF2855AC)
    AccentColor.AMBER -> Color(0xFF855000)
    AccentColor.ROSE -> Color(0xFF9D3258)
}

@Immutable
data class PortalStatusColors(
    val onTime: Color,
    val onTimeBg: Color,
    val delay: Color,
    val delayBg: Color,
    val cancelled: Color,
    val cancelledBg: Color,
    val boarding: Color,
    val boardingBg: Color,
    val muted: Color,
    val surfaceElevated: Color,
    val divider: Color
)

private val LightStatusColors = PortalStatusColors(
    // Foregrounds are darkened so small pill labels stay above 4.5:1 (WCAG AA).
    onTime = Color(0xFF157347),
    onTimeBg = StatusOnTimeBgLight,
    delay = Color(0xFF754600),
    delayBg = StatusDelayBgLight,
    cancelled = Color(0xFFB33127),
    cancelledBg = StatusCancelledBgLight,
    boarding = Color(0xFF1B6C9C),
    boardingBg = StatusBoardingBgLight,
    muted = Color(0xFF5C6874),
    surfaceElevated = Color.White,
    divider = Mist200
)

private val DarkStatusColors = PortalStatusColors(
    onTime = Color(0xFF34D399),
    onTimeBg = StatusOnTimeBg,
    delay = Color(0xFFF59E0B),
    delayBg = StatusDelayBg,
    cancelled = Color(0xFFF87171),
    cancelledBg = StatusCancelledBg,
    boarding = Color(0xFF67BDF0),
    boardingBg = StatusBoardingBg,
    muted = Color(0xFF9AA7B0),
    surfaceElevated = Color(0xFF1B2228),
    divider = Color(0xFF232B31)
)

val LocalPortalStatusColors = staticCompositionLocalOf { LightStatusColors }

@Immutable
data class PortalRarityColors(
    val common: Color,
    val commonBg: Color,
    val uncommon: Color,
    val uncommonBg: Color,
    val rare: Color,
    val rareBg: Color,
    val legendary: Color,
    val legendaryBg: Color
)

private val LightRarityColors = PortalRarityColors(
    common = Color(0xFF52606C),
    commonBg = Color(0xFFEEF2F5),
    uncommon = Teal700,
    uncommonBg = Teal100,
    rare = Color(0xFF2D5B86),
    rareBg = Color(0xFFD9EAF8),
    legendary = Color(0xFF754600),
    legendaryBg = Color(0xFFFFF3D6)
)

private val DarkRarityColors = PortalRarityColors(
    common = Color(0xFFB8C5D0),
    commonBg = Ink700,
    uncommon = Mint,
    uncommonBg = Color(0xFF123D38),
    rare = Color(0xFF8FB8E8),
    rareBg = Color(0xFF1A3448),
    legendary = AmberSoft,
    legendaryBg = Color(0xFF3A3118)
)

val LocalPortalRarityColors = staticCompositionLocalOf { LightRarityColors }

val LocalDesignStyle = staticCompositionLocalOf { DesignStyle.CLASSIC }
val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = Mint,
    onPrimary = Ink900,
    primaryContainer = Color(0xFF49351B),
    onPrimaryContainer = Teal200,
    secondary = Color(0xFF9CC7E8),
    onSecondary = Color(0xFF082436),
    secondaryContainer = Color(0xFF1A3448),
    onSecondaryContainer = Color(0xFFD3E8F8),
    background = Color(0xFF0B0F12),
    onBackground = Color(0xFFEDF5F8),
    surface = Color(0xFF13191E),
    onSurface = Color(0xFFEDF5F8),
    surfaceVariant = Color(0xFF24343D),
    onSurfaceVariant = Color(0xFFA6B8C2),
    outline = Color(0xFF475D69),
    outlineVariant = Color(0xFF30434D),
    error = Color(0xFFFF7A70),
    onError = Ink900
)

private val LightColorScheme = lightColorScheme(
    primary = Teal700,
    onPrimary = Color.White,
    primaryContainer = Teal100,
    onPrimaryContainer = Color(0xFF4A3000),
    secondary = Color(0xFF2D5B86),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9EAF8),
    onSecondaryContainer = Color(0xFF0F2D42),
    background = Color(0xFFF3F6F9),
    onBackground = Color(0xFF182028),
    surface = Color.White,
    onSurface = Color(0xFF182028),
    surfaceVariant = Color(0xFFE6EDF3),
    onSurfaceVariant = Color(0xFF52606C),
    outline = Mist200,
    outlineVariant = Color(0xFFE6ECEF),
    error = Color(0xFFD94A40),
    onError = Color.White
)

@Composable
fun PortalPasazeraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    designStyle: DesignStyle = DesignStyle.CLASSIC,
    accent: AccentColor = AccentColor.CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val vision = com.portalpasazera.ui.LocalVision.current
    val accentPrimary = vision.accent(darkTheme) ?: (if (darkTheme) accent.swatch() else accent.onLight())
    val themedScheme = colorScheme.copy(
        surface = if (darkTheme && vision.black=="1") Color.Black else colorScheme.surface,
        background = if (darkTheme && (vision.black=="1" || (vision.style=="Obsidian" && designStyle == DesignStyle.LIQUID_GLASS))) Color.Black else colorScheme.background,
        primary = accentPrimary,
        onPrimary = if (accentPrimary.luminance() > 0.179f) Color.Black else Color.White,
        primaryContainer = if (darkTheme) accentPrimary.copy(alpha = 0.20f).compositeOver(Color(0xFF13191E))
            else accentPrimary.copy(alpha = 0.28f).compositeOver(Color.White),
        onPrimaryContainer = colorScheme.onSurface
    )
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors
    val rarityColors = if (darkTheme) DarkRarityColors else LightRarityColors

    CompositionLocalProvider(
        LocalPortalStatusColors provides statusColors,
        LocalPortalRarityColors provides rarityColors,
        LocalDesignStyle provides designStyle,
        LocalIsDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = themedScheme,
            typography = PortalTypography,
            content = content
        )
    }
}

object PortalTheme {
    val status: PortalStatusColors
        @Composable get() = LocalPortalStatusColors.current

    val rarity: PortalRarityColors
        @Composable get() = LocalPortalRarityColors.current

    val design: DesignStyle
        @Composable get() = LocalDesignStyle.current

    val isGlass: Boolean
        @Composable get() = design == DesignStyle.LIQUID_GLASS

    val isDark: Boolean
        @Composable get() = LocalIsDarkTheme.current
}
