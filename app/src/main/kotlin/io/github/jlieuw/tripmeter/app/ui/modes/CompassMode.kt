package io.github.jlieuw.tripmeter.app.ui.modes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jlieuw.tripmeter.app.R
import io.github.jlieuw.tripmeter.app.data.CompassOverlay
import io.github.jlieuw.tripmeter.app.ui.components.HLine
import io.github.jlieuw.tripmeter.app.ui.components.OrientationFlex
import io.github.jlieuw.tripmeter.app.ui.components.VLine
import io.github.jlieuw.tripmeter.app.ui.theme.AccentColor
import io.github.jlieuw.tripmeter.app.ui.theme.LabelColor
import io.github.jlieuw.tripmeter.app.ui.theme.SeparatorColor
import io.github.jlieuw.tripmeter.engine.Compass
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.RayDiagram
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import io.github.jlieuw.tripmeter.app.ui.theme.ValueColor

/**
 * Kompas: Trip 1 and Trip 2, and a heading-up dial (up = the car's direction of travel) with the large
 * magnetic heading in the centre and a compass rose or an SRA-I ray diagram around it.
 * [headingDeg] is null until GPS has given a course.
 */
@Composable
fun CompassMode(
    trip1: TripUi,
    trip2: TripUi,
    headingDeg: Double?,
    overlay: CompassOverlay,
    calibrationText: String,
    onOverlay: (CompassOverlay) -> Unit,
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxHeight > maxWidth) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(2f).fillMaxSize()) {
                    Row(Modifier.fillMaxSize()) {
                        TripPanel(trip1, Modifier.weight(1f).fillMaxSize())
                        VLine()
                        TripPanel(trip2, Modifier.weight(1f).fillMaxSize())
                    }
                }
                HLine()
                DialWithControls(headingDeg, overlay, calibrationText, onOverlay, onCalibrate, Modifier.weight(5f).fillMaxSize())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(2f).fillMaxSize()) {
                    OrientationFlex(Modifier.fillMaxSize(), { TripPanel(trip1, it) }, { TripPanel(trip2, it) })
                }
                VLine()
                DialWithControls(headingDeg, overlay, calibrationText, onOverlay, onCalibrate, Modifier.weight(3f).fillMaxSize())
            }
        }
    }
}

@Composable
private fun DialWithControls(
    headingDeg: Double?,
    overlay: CompassOverlay,
    calibrationText: String,
    onOverlay: (CompassOverlay) -> Unit,
    onCalibrate: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val side: Dp = min(maxWidth.value, maxHeight.value).dp
            Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                Dial(headingDeg, overlay, Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        headingDeg?.let { Format.heading(it) } ?: "–",
                        fontSize = (side.value * 0.17f).sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        color = ValueColor,
                        maxLines = 1,
                    )
                    if (headingDeg == null) {
                        Text(
                            stringResource(R.string.compass_drive_to_start),
                            fontSize = 13.sp,
                            color = LabelColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = (side.value * 0.2f).dp),
                        )
                    }
                }
            }
        }
        val options = listOf(
            CompassOverlay.ROSE to stringResource(R.string.compass_overlay_rose),
            CompassOverlay.RAY_A to stringResource(R.string.compass_overlay_a),
            CompassOverlay.RAY_B to stringResource(R.string.compass_overlay_b),
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (o, label) ->
                SegmentedButton(
                    selected = overlay == o,
                    onClick = { onOverlay(o) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(label) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(calibrationText, color = LabelColor, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onCalibrate) { Text(stringResource(R.string.compass_calibrate)) }
        }
    }
}

/** Screen point at [angleDeg] clockwise from up, [r] from [c]. */
private fun polar(c: Offset, r: Float, angleDeg: Double): Offset {
    val a = Math.toRadians(angleDeg)
    return Offset(c.x + r * sin(a).toFloat(), c.y - r * cos(a).toFloat())
}

private fun DrawScope.label(tm: TextMeasurer, text: String, at: Offset, style: TextStyle) {
    val layout = tm.measure(text, style)
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
}

/** [top] with [bottom] (if any) centred underneath, the block centred on [at]. */
private fun DrawScope.stackedLabel(tm: TextMeasurer, top: String, bottom: String?, at: Offset, topStyle: TextStyle, bottomStyle: TextStyle) {
    val t = tm.measure(top, topStyle)
    val b = bottom?.let { tm.measure(it, bottomStyle) }
    val h = t.size.height + (b?.size?.height ?: 0)
    val y0 = at.y - h / 2f
    drawText(t, topLeft = Offset(at.x - t.size.width / 2f, y0))
    if (b != null) drawText(b, topLeft = Offset(at.x - b.size.width / 2f, y0 + t.size.height))
}

@Composable
private fun Dial(headingDeg: Double?, overlay: CompassOverlay, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    val valueColor = ValueColor
    val labelColor = LabelColor
    val accentColor = AccentColor
    val separatorColor = SeparatorColor
    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f * 0.98f
        val numberStyle = TextStyle(color = valueColor, fontSize = (size.minDimension * 0.06f).toSp(), fontWeight = FontWeight.Bold)
        val degStyle = TextStyle(color = labelColor, fontSize = (size.minDimension * 0.042f).toSp())

        // Driving direction: a mark at the top.
        val tip = Offset(c.x, c.y - r)
        val path = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(tip.x - r * 0.06f, tip.y + r * 0.1f)
            lineTo(tip.x + r * 0.06f, tip.y + r * 0.1f)
            close()
        }
        drawPath(path, accentColor)

        when (overlay) {
            CompassOverlay.ROSE -> {
                val ring = r * 0.86f
                drawCircle(separatorColor, radius = ring, center = c, style = Stroke(width = 2f))
                if (headingDeg != null) {
                    for (deg in 0 until 360 step 10) {
                        val screen = deg - headingDeg
                        val major = deg % 30 == 0
                        val inner = ring - if (major) r * 0.09f else r * 0.045f
                        drawLine(
                            if (major) valueColor else labelColor,
                            polar(c, inner, screen), polar(c, ring, screen),
                            strokeWidth = if (major) 4f else 2f, cap = StrokeCap.Round,
                        )
                        if (major) {
                            val cardinal = when (deg) { 0 -> "N"; 90 -> "O"; 180 -> "Z"; 270 -> "W"; else -> null }
                            val style = if (cardinal != null) {
                                numberStyle.copy(color = if (deg == 0) accentColor else valueColor)
                            } else {
                                degStyle
                            }
                            label(tm, cardinal ?: deg.toString(), polar(c, ring - r * 0.2f, screen), style)
                        }
                    }
                }
            }
            CompassOverlay.RAY_A, CompassOverlay.RAY_B -> {
                val diagram = if (overlay == CompassOverlay.RAY_A) RayDiagram.A else RayDiagram.B
                for (ray in RayDiagram.RAYS) {
                    val a = diagram.angleDeg(ray)
                    drawLine(labelColor, polar(c, r * 0.34f, a), polar(c, r * 0.58f, a), strokeWidth = 3f, cap = StrokeCap.Round)
                    // Number with its heading underneath, as one block, so side rays don't read as "3048°".
                    val heading = headingDeg?.let { Format.heading(Compass.normalize(it + a)) }
                    stackedLabel(tm, ray.toString(), heading, polar(c, r * 0.76f, a), numberStyle, degStyle)
                }
            }
        }
    }
}
