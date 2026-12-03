package io.github.jlieuw.tripmeter.app.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.jlieuw.tripmeter.app.ui.theme.ValueColor

/** Single-line monospace text with tabular figures whose font size shrinks to fit its box. */
@Composable
fun AutoSizeNumber(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = ValueColor,
    maxFontSize: TextUnit = 400.sp,
    minFontSize: TextUnit = 10.sp,
    fontWeight: FontWeight = FontWeight.Bold,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
        fun style(size: Float) = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = fontWeight,
            fontSize = size.sp,
            lineHeight = size.sp,
            fontFeatureSettings = "tnum",
        )
        // Monospace glyphs are equal width, so the fitted size only depends on the text length.
        val size = remember(text.length, maxW, maxH, maxFontSize, minFontSize) {
            var lo = minFontSize.value
            var hi = maxFontSize.value
            repeat(12) {
                val mid = (lo + hi) / 2
                val r = measurer.measure(text, style(mid), maxLines = 1, softWrap = false, constraints = Constraints())
                if (r.size.width <= maxW && r.size.height <= maxH) lo = mid else hi = mid
            }
            lo
        }
        BasicText(
            text = text,
            style = style(size).copy(color = color, textAlign = TextAlign.Center),
            maxLines = 1,
            softWrap = false,
        )
    }
}
