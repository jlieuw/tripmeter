package io.github.jlieuw.tripmeter.engine

import java.util.Locale

enum class ConstructionTool { MOVE, DRAW, EDIT, SCALE }

enum class DrawStyle { POINTS, FREEHAND }

/** Everything the construction page shows, apart from the image itself. */
data class ConstructionState(
    val paths: List<MeasurePath> = emptyList(),
    val scales: List<ScaleCalibration> = emptyList(),
    val selectedPathId: Long? = null,
    val activeScaleId: Long? = null,
    val tool: ConstructionTool = ConstructionTool.DRAW,
    val drawStyle: DrawStyle = DrawStyle.POINTS,
    /** Scale bar points placed so far in the Scale tool (0, 1 or 2). */
    val pendingScalePoints: List<ImagePoint> = emptyList(),
    val canUndo: Boolean = false,
) {
    val selectedPath: MeasurePath? get() = paths.firstOrNull { it.id == selectedPathId }

    /** The scale new paths get: the chosen one, else the first. */
    val activeScale: ScaleCalibration? get() = scales.firstOrNull { it.id == activeScaleId } ?: scales.firstOrNull()
}

/** A path point found by a hit test. */
data class PointRef(val pathId: Long, val index: Int)

/**
 * Editing operations of the construction page with undo. Not thread-safe: use from one thread.
 * Operations that report something to the user return the message text.
 */
class ConstructionEditor {
    private class Snapshot(
        val paths: List<MeasurePath>,
        val selectedPathId: Long?,
        val scales: List<ScaleCalibration>,
        val activeScaleId: Long?,
    )

    var state = ConstructionState()
        private set

    private val undoStack = ArrayDeque<Snapshot>()
    private var nextId = 1L
    /** Freehand stroke in progress: the path's points before it, and its raw (unsimplified) points. */
    private var strokePrefix: List<ImagePoint> = emptyList()
    private val strokeRaw = mutableListOf<ImagePoint>()

    /** Clears everything, e.g. when another image is opened. */
    fun reset() {
        undoStack.clear()
        strokeRaw.clear()
        nextId = 1L
        state = ConstructionState()
    }

    /**
     * Opens saved work: replaces everything with [paths] and [scales], with an empty undo history.
     * Starts in the Move tool, so looking around a saved construction does not add points by accident.
     */
    fun load(paths: List<MeasurePath>, scales: List<ScaleCalibration>, activeScaleId: Long?) {
        undoStack.clear()
        strokeRaw.clear()
        // New paths and scales must not reuse an id of the loaded ones.
        nextId = maxOf(paths.maxOfOrNull { it.id } ?: 0L, scales.maxOfOrNull { it.id } ?: 0L) + 1
        state = ConstructionState(
            paths = paths,
            scales = scales,
            activeScaleId = activeScaleId?.takeIf { id -> scales.any { it.id == id } },
            tool = ConstructionTool.MOVE,
        )
    }

    fun undo() {
        val s = undoStack.removeLastOrNull() ?: return
        state = state.copy(
            paths = s.paths,
            selectedPathId = s.selectedPathId,
            scales = s.scales,
            activeScaleId = s.activeScaleId,
            canUndo = undoStack.isNotEmpty(),
        )
    }

    private fun snapshot() {
        undoStack.addLast(Snapshot(state.paths, state.selectedPathId, state.scales, state.activeScaleId))
        if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
        state = state.copy(canUndo = true)
    }

    private fun updatePath(id: Long, f: (MeasurePath) -> MeasurePath) {
        state = state.copy(paths = state.paths.map { if (it.id == id) f(it) else it })
    }

    // ---- Tools ----

    /** Switches tool; returns a message instead when no further scale can be added. */
    fun setTool(tool: ConstructionTool): String? {
        if (tool == ConstructionTool.SCALE && state.scales.size >= Construction.MAX_SCALES) {
            return "Je kunt maximaal ${Construction.MAX_SCALES} schalen instellen. Verwijder er eerst een."
        }
        state = state.copy(tool = tool, pendingScalePoints = emptyList())
        return null
    }

    fun setDrawStyle(style: DrawStyle) {
        state = state.copy(drawStyle = style)
    }

    // ---- Paths ----

    /** Adds an empty path with the next free palette colour, selects it and switches to Draw. */
    fun newPath(): MeasurePath {
        snapshot()
        val p = createPath()
        state = state.copy(tool = ConstructionTool.DRAW)
        return p
    }

    private fun createPath(): MeasurePath {
        val color = Construction.PALETTE.firstOrNull { c -> state.paths.none { it.argb == c.argb } }
            ?: Construction.PALETTE[state.paths.size % Construction.PALETTE.size]
        var name = color.name
        var n = 2
        while (state.paths.any { it.name == name }) name = "${color.name} ${n++}"
        val p = MeasurePath(id = nextId++, name = name, argb = color.argb, scaleId = state.activeScale?.id)
        state = state.copy(paths = state.paths + p, selectedPathId = p.id)
        return p
    }

    /** The selected path (made visible), or a new one when none is selected. */
    private fun drawingPath(): MeasurePath {
        val p = state.selectedPath ?: createPath()
        if (!p.visible) updatePath(p.id) { it.copy(visible = true) }
        return state.selectedPath!!
    }

    /** Points tool: appends [p] to the drawing path (ignored when equal to the last point). */
    fun addPoint(p: ImagePoint) {
        if (state.selectedPath?.points?.lastOrNull() == p) return
        snapshot()
        val path = drawingPath()
        updatePath(path.id) { it.copy(points = it.points + p) }
    }

    /** Freehand: starts a stroke at [p]. Undo removes the whole stroke. */
    fun beginStroke(p: ImagePoint) {
        snapshot()
        val path = drawingPath()
        // Continue from the path's last point so a stroke joins the earlier ones.
        strokePrefix = path.points.dropLast(1)
        strokeRaw.clear()
        strokeRaw.add(path.points.lastOrNull() ?: p)
        if (strokeRaw.last() != p) strokeRaw.add(p)
        updatePath(path.id) { it.copy(points = strokePrefix + strokeRaw) }
    }

    /**
     * Freehand: extends the stroke to [p]. Raw points closer than a quarter of [tolerance] to the last
     * one are skipped; the path shows the whole raw stroke simplified with [tolerance] (image pixels).
     * Simplifying the raw stroke each time (not the previous result) keeps small steps from collapsing
     * a curve into a straight line.
     */
    fun extendStroke(p: ImagePoint, tolerance: Float) {
        val path = state.selectedPath ?: return
        if (strokeRaw.isEmpty()) return
        if (p.distanceTo(strokeRaw.last()) <= tolerance / 4f) return
        strokeRaw.add(p)
        val simplified = strokePrefix + Construction.simplify(strokeRaw, tolerance)
        updatePath(path.id) { it.copy(points = simplified) }
    }

    /** Selects a path and makes its scale the active one. */
    fun selectPath(id: Long?) {
        val p = state.paths.firstOrNull { it.id == id }
        state = state.copy(selectedPathId = p?.id)
        if (p != null) Construction.scaleFor(p, state.scales)?.let { state = state.copy(activeScaleId = it.id) }
    }

    /** The visible path closest to [p] within [radius] (image pixels), or null. */
    fun pathAt(p: ImagePoint, radius: Float): MeasurePath? =
        state.paths.filter { it.visible && it.points.isNotEmpty() }
            .map { it to Construction.distanceToPolyline(p, it.points) }
            .filter { it.second <= radius }
            .minByOrNull { it.second }?.first

    /** The point closest to [p] within [radius]; points of the selected path win over others. */
    fun pointAt(p: ImagePoint, radius: Float): PointRef? {
        fun nearest(paths: List<MeasurePath>): PointRef? = paths
            .flatMap { path -> path.points.mapIndexed { i, q -> Triple(path.id, i, q.distanceTo(p)) } }
            .filter { it.third <= radius }
            .minByOrNull { it.third }
            ?.let { PointRef(it.first, it.second) }
        val visible = state.paths.filter { it.visible }
        return nearest(visible.filter { it.id == state.selectedPathId }) ?: nearest(visible)
    }

    /** Starts dragging a point: records undo once for the whole drag and selects its path. */
    fun beginMovePoint(ref: PointRef) {
        snapshot()
        selectPath(ref.pathId)
    }

    fun movePoint(ref: PointRef, to: ImagePoint) {
        updatePath(ref.pathId) { path ->
            if (ref.index !in path.points.indices) path
            else path.copy(points = path.points.toMutableList().also { it[ref.index] = to })
        }
    }

    fun renamePath(id: Long, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        snapshot()
        updatePath(id) { it.copy(name = n) }
    }

    fun setPathColor(id: Long, argb: Long) {
        snapshot()
        updatePath(id) { it.copy(argb = argb) }
    }

    fun toggleVisible(id: Long) {
        snapshot()
        updatePath(id) { it.copy(visible = !it.visible) }
    }

    /** Removes all points so the path can be drawn again; it stays selected. */
    fun clearPoints(id: Long) {
        snapshot()
        updatePath(id) { it.copy(points = emptyList()) }
        state = state.copy(selectedPathId = id)
    }

    fun deletePath(id: Long) {
        snapshot()
        state = state.copy(
            paths = state.paths.filterNot { it.id == id },
            selectedPathId = state.selectedPathId.takeIf { it != id },
        )
    }

    fun deleteAllPaths() {
        if (state.paths.isEmpty()) return
        snapshot()
        state = state.copy(paths = emptyList(), selectedPathId = null)
    }

    /** Measures a path with another scale; returns the confirmation message, null if unchanged. */
    fun setPathScale(pathId: Long, scaleId: Long): String? {
        val path = state.paths.firstOrNull { it.id == pathId } ?: return null
        val scale = state.scales.firstOrNull { it.id == scaleId } ?: return null
        if (Construction.scaleFor(path, state.scales)?.id == scaleId) return null
        snapshot()
        updatePath(pathId) { it.copy(scaleId = scaleId) }
        return "${path.name} wordt nu gemeten met ${scale.name}"
    }

    // ---- Scales ----

    /** Scale tool: places the start, then the end of the scale bar. */
    fun addScalePoint(p: ImagePoint) {
        val pending = state.pendingScalePoints
        if (pending.size >= 2) return
        // The end must differ from the start, or no scale can be computed.
        if (pending.size == 1 && pending[0].distanceTo(p) < 1f) return
        state = state.copy(pendingScalePoints = state.pendingScalePoints + p)
    }

    fun cancelScale() {
        state = state.copy(pendingScalePoints = emptyList())
    }

    /** First unused name "Schaal N", counting from the number of scales + 1. */
    fun defaultScaleName(): String {
        var n = state.scales.size + 1
        while (state.scales.any { it.name == "Schaal $n" }) n++
        return "Schaal $n"
    }

    /**
     * Adds the scale for the two placed points; [meters] is the real distance between them.
     * Returns the confirmation message, or null when the scale is invalid.
     */
    fun confirmScale(name: String, meters: Double): String? {
        val pts = state.pendingScalePoints
        if (pts.size < 2 || state.scales.size >= Construction.MAX_SCALES) return null
        val px = pts[0].distanceTo(pts[1])
        if (px < 1f || !(meters > 0.0) || !meters.isFinite()) return null
        snapshot()
        val scale = ScaleCalibration(nextId++, name.trim().ifEmpty { defaultScaleName() }, pts[0], pts[1], meters)
        state = state.copy(
            scales = state.scales + scale,
            activeScaleId = scale.id,
            pendingScalePoints = emptyList(),
            tool = ConstructionTool.DRAW,
        )
        var extra = ""
        if (state.scales.size > 1) {
            // A new scale applies to new paths: start a new one unless the selected path is still empty.
            val sel = state.selectedPath
            if (sel != null && sel.points.isEmpty()) updatePath(sel.id) { it.copy(scaleId = scale.id) }
            else state = state.copy(selectedPathId = null)
            extra = ". Nieuwe paden gebruiken deze."
        }
        return "${scale.name} ingesteld: 100 px = ${Construction.meters(scale.metersPerPixel * 100)}$extra"
    }

    /** Renames a scale and/or changes its real distance. */
    fun updateScale(id: Long, name: String, meters: Double) {
        val old = state.scales.firstOrNull { it.id == id } ?: return
        if (!(meters > 0.0) || !meters.isFinite()) return
        snapshot()
        val updated = old.copy(name = name.trim().ifEmpty { old.name }, meters = meters)
        state = state.copy(scales = state.scales.map { if (it.id == id) updated else it })
    }

    fun setActiveScale(id: Long) {
        if (state.scales.any { it.id == id }) state = state.copy(activeScaleId = id)
    }

    /** Removes a scale; paths that used it fall back to the first remaining scale. */
    fun removeScale(id: Long) {
        if (state.scales.none { it.id == id }) return
        snapshot()
        state = state.copy(
            scales = state.scales.filterNot { it.id == id },
            paths = state.paths.map { if (it.scaleId == id) it.copy(scaleId = null) else it },
            activeScaleId = state.activeScaleId.takeIf { it != id },
        )
    }

    /** Hint for the current tool, shown above the map. */
    fun hint(): String = when (state.tool) {
        ConstructionTool.MOVE -> "Sleep om te verplaatsen, knijp om te zoomen. Tik op een pad om het te selecteren."
        ConstructionTool.DRAW -> {
            val base = when (state.drawStyle) {
                DrawStyle.POINTS -> "Raak aan, schuif naar de exacte plek en laat los om een punt toe te voegen. Twee vingers: verplaatsen/zoomen."
                DrawStyle.FREEHAND -> "Teken met één vinger langs de weg. Twee vingers: verplaatsen/zoomen."
            }
            state.selectedPath?.let { "$base Tekent: ${it.name}" } ?: base
        }
        ConstructionTool.EDIT -> "Sleep een punt van een pad om het te verplaatsen. Twee vingers: verplaatsen/zoomen."
        ConstructionTool.SCALE -> String.format(
            Locale.US,
            "Schaal %d van %d: %s",
            state.scales.size + 1,
            Construction.MAX_SCALES,
            if (state.pendingScalePoints.isEmpty()) "plaats een punt op het BEGIN (0) van de schaalbalk."
            else "plaats nu een punt op het EINDE van de schaalbalk.",
        )
    }

    companion object {
        const val MAX_UNDO = 200
    }
}
