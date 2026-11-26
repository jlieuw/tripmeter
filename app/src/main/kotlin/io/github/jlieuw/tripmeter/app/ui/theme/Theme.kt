package io.github.jlieuw.tripmeter.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PanelColor = Color(0xFF14181C)
val LabelColor = Color(0xFF9AA4AE)
val AccentColor = Color(0xFFFFB300)

/** Thin lines between values on the main screens (no panel boxes). */
val SeparatorColor = Color(0xFF2A2F35)

private val RallyDarkColors = darkColorScheme(
    primary = AccentColor,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0B0D0F),
    onSurface = Color.White,
    surfaceVariant = PanelColor,
    onSurfaceVariant = LabelColor,
)

/** Always dark: the app is used mounted in a car, often at night. */
@Composable
fun TripmeterTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RallyDarkColors, content = content)
}
