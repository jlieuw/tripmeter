package io.github.jlieuw.tripmeter.app.ui.construction

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jlieuw.tripmeter.app.construction.ConstructionViewModel
import io.github.jlieuw.tripmeter.app.ui.theme.BrandAmber
import io.github.jlieuw.tripmeter.engine.Construction
import io.github.jlieuw.tripmeter.engine.ConstructionState
import io.github.jlieuw.tripmeter.engine.ConstructionTool
import io.github.jlieuw.tripmeter.engine.DrawStyle
import io.github.jlieuw.tripmeter.engine.ImagePoint
import io.github.jlieuw.tripmeter.engine.LabelBox
import io.github.jlieuw.tripmeter.engine.LabelLayout
import io.github.jlieuw.tripmeter.engine.PointRef
import kotlin.math.max
import kotlin.math.min
import androidx.compose.material3.MaterialTheme

/** Touch radius for grabbing a path point in the Edit tool. */
private val GRAB_RADIUS = 32.dp

/** Touch radius for selecting a path by tapping it. */
private val TAP_RADIUS = 24.dp

/** Freehand simplification tolerance, on screen. */
private val FREEHAND_TOLERANCE = 2.dp

/** Magnifier shown while placing a point. */
private val LOUPE_RADIUS = 56.dp
private val LOUPE_DISTANCE = 100.dp
private const val LOUPE_MAGNIFICATION = 2.5f

/**
 * The map with the paths drawn on it. One finger acts according to the current tool; two fingers
 * always move and zoom.
 */
@Composable
fun MapCanvas(
    vm: ConstructionViewModel,
    image: Bitmap,
    state: ConstructionState,
    fitRequest: Int,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(image) { image.asImageBitmap() }
    var zoom by remember(image) { mutableFloatStateOf(1f) }
    var pan by remember(image) { mutableStateOf(Offset.Zero) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var aim by remember { mutableStateOf<Offset?>(null) }
    val current by rememberUpdatedState(state)
    val textMeasurer = rememberTextMeasurer()

    fun fitZoom(): Float =
        if (viewSize.width == 0 || viewSize.height == 0) 1f
        else min(viewSize.width.toFloat() / bitmap.width, viewSize.height.toFloat() / bitmap.height)

    // Fit on a new image or an explicit request. Other size changes (path list growing, hint text,
    // rotation) keep the zoom and only keep the view centred.
    var fittedRequest by remember(bitmap) { mutableStateOf<Int?>(null) }
    var lastSize by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(fitRequest, viewSize, bitmap) {
        if (viewSize.width == 0 || viewSize.height == 0) return@LaunchedEffect
        if (fittedRequest != fitRequest) {
            zoom = fitZoom()
            pan = Offset((viewSize.width - bitmap.width * zoom) / 2f, (viewSize.height - bitmap.height * zoom) / 2f)
            fittedRequest = fitRequest
        } else if (lastSize != IntSize.Zero && lastSize != viewSize) {
            pan += Offset((viewSize.width - lastSize.width) / 2f, (viewSize.height - lastSize.height) / 2f)
        }
        lastSize = viewSize
    }

    fun toImage(s: Offset) = ImagePoint((s.x - pan.x) / zoom, (s.y - pan.y) / zoom)
    fun toScreen(p: ImagePoint) = Offset(p.x * zoom + pan.x, p.y * zoom + pan.y)

    // Only the empty area around the map follows the theme; marks on the map keep fixed colours.
    val backdrop = MaterialTheme.colorScheme.background

    Canvas(
        modifier
            .clipToBounds()
            // Keeps edge swipes for drawing instead of the system back gesture (that would cancel the
            // touch, and a cancelled touch looks like a release that places a point).
            .systemGestureExclusion()
            .onSizeChanged { viewSize = it }
            .pointerInput(bitmap) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val st = current
                    val tool = st.tool
                    val start = down.position
                    val aiming = tool == ConstructionTool.SCALE ||
                        (tool == ConstructionTool.DRAW && st.drawStyle == DrawStyle.POINTS)
                    val grab: PointRef? =
                        if (tool == ConstructionTool.EDIT) vm.pointAt(toImage(start), GRAB_RADIUS.toPx() / zoom) else null
                    var multi = false
                    var moved = false
                    var stroking = false
                    var dragging = false
                    var last = start
                    if (aiming) aim = start

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            if (!multi) {
                                when {
                                    aiming -> {
                                        val p = toImage(last)
                                        if (tool == ConstructionTool.SCALE) vm.addScalePoint(p) else vm.addPoint(p)
                                    }
                                    !moved && (tool == ConstructionTool.MOVE || tool == ConstructionTool.EDIT) ->
                                        vm.selectPath(vm.pathAt(toImage(start), TAP_RADIUS.toPx() / zoom)?.id)
                                }
                            }
                            event.changes.forEach { it.consume() }
                            aim = null
                            break
                        }
                        if (pressed.size >= 2) {
                            // Two fingers: move and zoom, and drop whatever one finger was doing.
                            if (!multi && (stroking || dragging)) {
                                // The first finger had already started drawing or dragging: take it back.
                                vm.undo()
                                stroking = false
                                dragging = false
                            }
                            multi = true
                            aim = null
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val newZoom = (zoom * event.calculateZoom()).coerceIn(fitZoom() / 2f, max(fitZoom() * 20f, 8f))
                            // Keep the image point under the previous centroid under the current one.
                            pan = centroid - (centroid - event.calculatePan() - pan) * (newZoom / zoom)
                            zoom = newZoom
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        if (multi) continue // one finger left after zooming: wait for it to lift

                        val change = pressed.first()
                        val pos = change.position
                        if (!moved && (pos - start).getDistance() > slop) moved = true
                        when {
                            aiming -> aim = pos
                            tool == ConstructionTool.DRAW -> if (moved) {
                                if (!stroking) {
                                    stroking = true
                                    vm.beginStroke(toImage(start))
                                }
                                vm.extendStroke(toImage(pos), FREEHAND_TOLERANCE.toPx() / zoom)
                            }
                            grab != null -> if (moved) {
                                if (!dragging) {
                                    dragging = true
                                    vm.beginMovePoint(grab)
                                }
                                vm.movePoint(grab, toImage(pos))
                            }
                            else -> if (moved) pan += pos - change.previousPosition
                        }
                        last = pos
                        change.consume()
                    }
                }
            },
    ) {
        drawRect(backdrop)
        withTransform({
            translate(pan.x, pan.y)
            scale(zoom, zoom, Offset.Zero)
        }) {
            drawScene(bitmap, current, 1f / zoom)
        }

        // Length labels at the end of each measurable visible path, in screen coordinates.
        // Labels of paths ending at the same point (e.g. two routes to B) are stacked, not overlapped.
        val labelStyle = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        val pad = 4.dp.toPx()
        val labels = current.paths
            .filter { it.visible && it.isMeasurable }
            .map { p -> p to textMeasurer.measure(Construction.lengthLabel(p, current.scales), labelStyle) }
        val boxes = labels.map { (p, layout) ->
            val end = toScreen(p.points.last())
            val w = layout.size.width + 2 * pad
            LabelBox(
                (end.x + 8.dp.toPx()).coerceAtMost(viewSize.width - w).coerceAtLeast(0f),
                (end.y - 28.dp.toPx()).coerceAtLeast(0f),
                w,
                layout.size.height.toFloat(),
            )
        }
        LabelLayout.avoidOverlap(boxes, gap = 2.dp.toPx(), maxY = viewSize.height.toFloat()).forEachIndexed { i, b ->
            val (p, layout) = labels[i]
            drawRoundRect(Color(p.argb), Offset(b.x, b.y), Size(b.w, b.h), CornerRadius(pad))
            drawText(layout, topLeft = Offset(b.x + pad, b.y))
        }

        aim?.let { a -> drawAim(bitmap, current, a, toImage(a), zoom * LOUPE_MAGNIFICATION) }
    }
}

/** Draws the map and paths in image coordinates; [u] is the size of one screen pixel in image pixels. */
private fun DrawScope.drawScene(bitmap: ImageBitmap, state: ConstructionState, u: Float) {
    drawImage(bitmap)
    val width = 4.dp.toPx() * u
    for (p in state.paths) {
        if (!p.visible || p.points.isEmpty()) continue
        val color = Color(p.argb)
        val selected = p.id == state.selectedPathId
        val pts = p.points.map { Offset(it.x, it.y) }
        if (pts.size >= 2) {
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
            }
            if (selected) {
                drawPath(path, Color.White, style = Stroke(width + 4.dp.toPx() * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawPath(path, color, style = Stroke(if (selected) width * 1.5f else width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        drawCircle(color, width * 1.6f, pts[0])

        val handles = when (state.tool) {
            ConstructionTool.EDIT -> true
            ConstructionTool.DRAW -> selected && state.drawStyle == DrawStyle.POINTS
            else -> false
        }
        if (handles) {
            val r = (if (state.tool == ConstructionTool.EDIT) (if (selected) 7.dp else 5.dp) else 3.dp).toPx() * u
            for (o in pts) {
                drawCircle(Color.White, r + 1.5.dp.toPx() * u, o)
                drawCircle(color, r, o)
            }
        }
    }

    if (state.tool == ConstructionTool.SCALE) {
        for (s in state.scales) drawScaleBar(Offset(s.start.x, s.start.y), Offset(s.end.x, s.end.y), Color.White, u)
        val pending = state.pendingScalePoints.map { Offset(it.x, it.y) }
        if (pending.size == 2) drawScaleBar(pending[0], pending[1], BrandAmber, u)
        for (o in pending) {
            drawCircle(Color.Black, 6.dp.toPx() * u, o)
            drawCircle(BrandAmber, 4.dp.toPx() * u, o)
        }
    }
}

private fun DrawScope.drawScaleBar(a: Offset, b: Offset, color: Color, u: Float) {
    drawLine(Color.Black, a, b, 5.dp.toPx() * u, StrokeCap.Round)
    drawLine(color, a, b, 3.dp.toPx() * u, StrokeCap.Round)
}

/** Crosshair at the finger and a magnifier beside it showing exactly where the point will go. */
private fun DrawScope.drawAim(
    bitmap: ImageBitmap,
    state: ConstructionState,
    screen: Offset,
    image: ImagePoint,
    loupeZoom: Float,
) {
    drawCrosshair(screen, 14.dp.toPx())

    val r = LOUPE_RADIUS.toPx()
    val d = LOUPE_DISTANCE.toPx()
    val center = if (screen.y - d - r >= 0f) Offset(screen.x, screen.y - d) else Offset(screen.x, screen.y + d)
    val clip = Path().apply { addOval(Rect(center, r)) }
    clipPath(clip) {
        drawRect(Color.Black, topLeft = center - Offset(r, r), size = Size(2 * r, 2 * r))
        withTransform({
            translate(center.x, center.y)
            scale(loupeZoom, loupeZoom, Offset.Zero)
            translate(-image.x, -image.y)
        }) {
            drawScene(bitmap, state, 1f / loupeZoom)
        }
    }
    drawCircle(Color.White, r, center, style = Stroke(2.dp.toPx()))
    drawCrosshair(center, 10.dp.toPx())
}

private fun DrawScope.drawCrosshair(c: Offset, arm: Float) {
    val w = 1.5.dp.toPx()
    for (color in listOf(Color.Black to w * 3, BrandAmber to w)) {
        drawLine(color.first, c - Offset(arm, 0f), c + Offset(arm, 0f), color.second)
        drawLine(color.first, c - Offset(0f, arm), c + Offset(0f, arm), color.second)
    }
}
