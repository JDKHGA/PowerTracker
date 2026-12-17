package com.example.powertracker.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// The palette is taken from the launcher icon: deep indigo, periwinkle rings, yellow bolt.
// Screens should read colors from MaterialTheme.colorScheme or PowerTheme.colors, never
// from literals, so that light and dark mode both work.

private val Night = Color(0xFF2E2A7A)
private val Bolt = Color(0xFFFBBF24)
private val Ink = Color(0xFF1B1938)

internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF3D38A6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E3FB),
    onPrimaryContainer = Color(0xFF2A2670),
    secondary = Color(0xFF5B5FD6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E3FB),
    onSecondaryContainer = Color(0xFF2A2670),
    tertiary = Bolt,
    onTertiary = Ink,
    background = Color(0xFFF4F4FA),
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFECECF6),
    onSurfaceVariant = Color(0xFF5D5B7A),
    surfaceTint = Color(0xFF3D38A6),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE3E2F0),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFECECF6),
    outline = Color(0xFF8B89A8),
    outlineVariant = Color(0xFFE3E2F0),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF7A1A14),
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFB4B6FF),
    onPrimary = Color(0xFF1D1957),
    primaryContainer = Color(0xFF35318A),
    onPrimaryContainer = Color(0xFFE4E3FB),
    secondary = Color(0xFF7B7FEE),
    onSecondary = Color(0xFF12112A),
    secondaryContainer = Color(0xFF35318A),
    onSecondaryContainer = Color(0xFFE4E3FB),
    tertiary = Bolt,
    onTertiary = Ink,
    background = Color(0xFF111024),
    onBackground = Color(0xFFEDECFA),
    surface = Color(0xFF1C1A38),
    onSurface = Color(0xFFEDECFA),
    surfaceVariant = Color(0xFF2A2850),
    onSurfaceVariant = Color(0xFFABA9CB),
    surfaceTint = Color(0xFFB4B6FF),
    surfaceBright = Color(0xFF2A2850),
    surfaceDim = Color(0xFF111024),
    surfaceContainerLowest = Color(0xFF111024),
    surfaceContainerLow = Color(0xFF1C1A38),
    surfaceContainer = Color(0xFF1C1A38),
    surfaceContainerHigh = Color(0xFF232146),
    surfaceContainerHighest = Color(0xFF2A2850),
    outline = Color(0xFF7876A0),
    outlineVariant = Color(0xFF302E57),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF5C0F0A),
    errorContainer = Color(0xFF5A1D1A),
    onErrorContainer = Color(0xFFFFDAD5),
)

/** Colors that Material's scheme has no slot for. */
@Immutable
data class PowerColors(
    /** The indigo panel that carries the balance and the sign-in header. */
    val panel: Color,
    val onPanel: Color,
    val onPanelMuted: Color,
    /** Unlit ticks on the runway. */
    val panelTrack: Color,
    /** Lit ticks, and the one main action on a panel. */
    val bolt: Color,
    val onBolt: Color,
    /** Replaces [bolt] on the runway when the balance is nearly gone. */
    val low: Color,
    val chart: Color,
)

internal val LightPowerColors = PowerColors(
    panel = Night,
    onPanel = Color.White,
    onPanelMuted = Color(0xFFC3C2F0),
    panelTrack = Color(0xFF524EA6),
    bolt = Bolt,
    onBolt = Ink,
    low = Color(0xFFFF9478),
    chart = Color(0xFF5B5FD6),
)

internal val DarkPowerColors = LightPowerColors.copy(
    panel = Color(0xFF2B2772),
    chart = Color(0xFF7B7FEE),
)

internal val LocalPowerColors = staticCompositionLocalOf { LightPowerColors }
