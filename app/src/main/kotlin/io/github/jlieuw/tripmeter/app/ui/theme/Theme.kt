package io.github.jlieuw.tripmeter.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.jlieuw.tripmeter.app.data.ThemeMode

/** App colours beyond the Material scheme; one set per theme. */
@Immutable
data class TripmeterColors(
    val panel: Color,
    val label: Color,
    val accent: Color,
    /** Thin lines between values on the main screens (no panel boxes). */
    val separator: Color,
    /** Large values and other primary text. */
    val value: Color,
    /** GPS / permission message bar. */
    val warningBar: Color,
    val onWarningBar: Color,
    val gpsReady: Color,
    val gpsWeak: Color,
    val gpsNone: Color,
)

/** The amber of the brand; also used for marks drawn on top of map photos, whatever the theme. */
val BrandAmber = Color(0xFFFFB300)

private val DarkAppColors = TripmeterColors(
    panel = Color(0xFF14181C),
    label = Color(0xFF9AA4AE),
    accent = BrandAmber,
    separator = Color(0xFF2A2F35),
    value = Color.White,
    warningBar = Color(0xFF5A3A00),
    onWarningBar = Color.White,
    gpsReady = Color(0xFF1B3A1F),
    gpsWeak = Color(0xFF3E3300),
    gpsNone = Color(0xFF4A1C1C),
)

private val LightAppColors = TripmeterColors(
    panel = Color(0xFFE9ECEF),
    label = Color(0xFF5C6670),
    // Darker amber: the brand amber is too faint as text on white.
    accent = Color(0xFFA15C00),
    separator = Color(0xFFD3D8DD),
    value = Color(0xFF111417),
    warningBar = Color(0xFFFFE0B2),
    onWarningBar = Color(0xFF3A2500),
    gpsReady = Color(0xFFC8E6C9),
    gpsWeak = Color(0xFFFFF0B3),
    gpsNone = Color(0xFFFFCDD2),
)

private val RallyDarkColors = darkColorScheme(
    primary = DarkAppColors.accent,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = DarkAppColors.value,
    surface = Color(0xFF0B0D0F),
    onSurface = DarkAppColors.value,
    surfaceVariant = DarkAppColors.panel,
    onSurfaceVariant = DarkAppColors.label,
)

private val RallyLightColors = lightColorScheme(
    primary = LightAppColors.accent,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = LightAppColors.value,
    surface = Color(0xFFF7F8F9),
    onSurface = LightAppColors.value,
    surfaceVariant = LightAppColors.panel,
    onSurfaceVariant = LightAppColors.label,
)

private val LocalTripmeterColors = staticCompositionLocalOf { DarkAppColors }

val PanelColor: Color @Composable @ReadOnlyComposable get() = LocalTripmeterColors.current.panel
val LabelColor: Color @Composable @ReadOnlyComposable get() = LocalTripmeterColors.current.label
val AccentColor: Color @Composable @ReadOnlyComposable get() = LocalTripmeterColors.current.accent
val SeparatorColor: Color @Composable @ReadOnlyComposable get() = LocalTripmeterColors.current.separator
val ValueColor: Color @Composable @ReadOnlyComposable get() = LocalTripmeterColors.current.value

/** All app colours of the current theme. */
val AppColors: TripmeterColors @Composable @ReadOnlyComposable get() = LocalTripmeterColors.current

/** Whether [mode] resolves to the dark theme; AUTO follows the system setting. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.AUTO -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Rally theme; [dark] comes from the user's [ThemeMode] (default dark, e.g. for previews). */
@Composable
fun TripmeterTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTripmeterColors provides if (dark) DarkAppColors else LightAppColors) {
        MaterialTheme(colorScheme = if (dark) RallyDarkColors else RallyLightColors, content = content)
    }
}
