package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConstructionTest {
    private fun pt(x: Number, y: Number) = ImagePoint(x.toFloat(), y.toFloat())
    private fun path(id: Long, vararg pts: ImagePoint, scaleId: Long? = null) =
        MeasurePath(id, "P$id", 0xFF000000, pts.toList(), scaleId = scaleId)

    // 100 px on the scale bar is 50 m.
    private val half = ScaleCalibration(1, "S1", pt(0, 0), pt(100, 0), 50.0)
    private val double = ScaleCalibration(2, "S2", pt(0, 0), pt(0, 10), 20.0)

    @Test fun pixel_length_sums_segments() =
        assertEquals(10f, path(1, pt(0, 0), pt(3, 4), pt(6, 8)).pixelLength(), 1e-4f)

    @Test fun length_without_scale_is_pixels() {
        val p = path(1, pt(0, 0), pt(30, 40))
        assertEquals(50.0, Construction.length(p, emptyList()), 1e-6)
        assertEquals("50 px", Construction.lengthLabel(p, emptyList()))
    }

    @Test fun length_uses_own_scale_else_first() {
        val p = path(1, pt(0, 0), pt(200, 0))
        assertEquals(100.0, Construction.length(p, listOf(half, double)), 1e-6)
        assertEquals(400.0, Construction.length(p.copy(scaleId = 2), listOf(half, double)), 1e-6)
        // Unknown scale id falls back to the first scale.
        assertEquals(100.0, Construction.length(p.copy(scaleId = 99), listOf(half, double)), 1e-6)
    }

    @Test fun meter_labels() {
        assertEquals("12.3 m", Construction.meters(12.34))
        assertEquals("123 m", Construction.meters(123.4))
        assertEquals("1.23 km", Construction.meters(1234.0))
    }

    @Test fun ranking_orders_shortest_first_with_differences() {
        val a = path(1, pt(0, 0), pt(300, 0)) // 150 m
        val b = path(2, pt(0, 0), pt(200, 0)) // 100 m
        val c = path(3, pt(0, 0), pt(250, 0)) // 125 m
        val notMeasurable = path(4, pt(0, 0))
        val r = Construction.ranking(listOf(a, b, c, notMeasurable), listOf(half))
        assertEquals(setOf(1L, 2L, 3L), r.keys)
        assertEquals(1, r.getValue(2).rank)
        assertTrue(r.getValue(2).isShortest)
        assertEquals(2, r.getValue(3).rank)
        assertEquals(25.0, r.getValue(3).diff, 1e-6)
        assertEquals(25.0, r.getValue(3).diffPercent, 1e-6)
        assertTrue(r.getValue(1).isLongest)
        assertFalse(r.getValue(3).isLongest)
        assertEquals("+50.0 m (+50.0%)", Construction.diffLabel(r.getValue(1), hasScale = true))
    }

    @Test fun single_path_is_shortest_not_longest() {
        val r = Construction.ranking(listOf(path(1, pt(0, 0), pt(1, 0))), emptyList()).getValue(1)
        assertTrue(r.isShortest)
        assertFalse(r.isLongest)
    }

    @Test fun simplify_drops_collinear_points_keeps_corners() {
        val line = listOf(pt(0, 0), pt(1, 0.1), pt(2, 0), pt(3, 0), pt(3, 3))
        assertEquals(listOf(pt(0, 0), pt(3, 0), pt(3, 3)), Construction.simplify(line, 0.5f))
        assertEquals(line, Construction.simplify(line, 0.01f))
    }

    @Test fun distance_to_segment_clamps_to_ends() {
        assertEquals(5f, Construction.distanceToSegment(pt(-3, 4), pt(0, 0), pt(10, 0)), 1e-4f)
        assertEquals(4f, Construction.distanceToSegment(pt(5, 4), pt(0, 0), pt(10, 0)), 1e-4f)
    }
}

class ConstructionEditorTest {
    private fun pt(x: Number, y: Number) = ImagePoint(x.toFloat(), y.toFloat())

    @Test fun drawing_creates_a_path_with_the_first_palette_colour() {
        val e = ConstructionEditor()
        e.addPoint(pt(0, 0))
        e.addPoint(pt(10, 0))
        val p = e.state.paths.single()
        assertEquals("Rood", p.name)
        assertEquals(Construction.PALETTE[0].argb, p.argb)
        assertEquals(listOf(pt(0, 0), pt(10, 0)), p.points)
        assertEquals(p.id, e.state.selectedPathId)
    }

    @Test fun duplicate_point_is_ignored() {
        val e = ConstructionEditor()
        e.addPoint(pt(1, 1))
        e.addPoint(pt(1, 1))
        assertEquals(1, e.state.paths.single().points.size)
    }

    @Test fun new_paths_take_next_free_colour_and_unique_names() {
        val e = ConstructionEditor()
        e.newPath()
        e.newPath()
        assertEquals(listOf("Rood", "Blauw"), e.state.paths.map { it.name })
        e.setPathColor(e.state.paths[1].id, Construction.PALETTE[0].argb) // both red now
        e.renamePath(e.state.paths[1].id, "Groen")
        val third = e.newPath()
        assertEquals("Blauw", third.name)
        val fourth = e.newPath()
        assertEquals("Groen 2", fourth.name)
    }

    @Test fun undo_restores_previous_state() {
        val e = ConstructionEditor()
        assertFalse(e.state.canUndo)
        e.addPoint(pt(0, 0))
        e.addPoint(pt(5, 0))
        e.undo()
        assertEquals(listOf(pt(0, 0)), e.state.paths.single().points)
        e.undo()
        assertTrue(e.state.paths.isEmpty())
        assertFalse(e.state.canUndo)
    }

    @Test fun undo_history_is_capped() {
        val e = ConstructionEditor()
        repeat(ConstructionEditor.MAX_UNDO + 50) { e.addPoint(pt(it, 0)) }
        repeat(ConstructionEditor.MAX_UNDO) { e.undo() }
        assertFalse(e.state.canUndo)
        assertEquals(50, e.state.paths.single().points.size)
    }

    @Test fun freehand_stroke_is_simplified_and_undone_as_a_whole() {
        val e = ConstructionEditor()
        e.setDrawStyle(DrawStyle.FREEHAND)
        e.beginStroke(pt(0, 0))
        for (x in 1..100) e.extendStroke(pt(x, 0), tolerance = 2f)
        e.extendStroke(pt(100, 50), tolerance = 2f)
        assertEquals(listOf(pt(0, 0), pt(100, 0), pt(100, 50)), e.state.paths.single().points)
        e.beginStroke(pt(100, 50))
        e.extendStroke(pt(150, 50), tolerance = 2f)
        assertEquals(4, e.state.paths.single().points.size)
        e.undo()
        assertEquals(3, e.state.paths.single().points.size)
    }

    @Test fun freehand_skips_points_closer_than_quarter_tolerance() {
        val e = ConstructionEditor()
        e.beginStroke(pt(0, 0))
        e.extendStroke(pt(0.5, 0), tolerance = 4f)
        assertEquals(1, e.state.paths.single().points.size)
    }

    @Test fun scale_is_set_from_two_points() {
        val e = ConstructionEditor()
        e.setTool(ConstructionTool.SCALE)
        e.addScalePoint(pt(0, 0))
        e.addScalePoint(pt(200, 0))
        val msg = e.confirmScale("", 1000.0)
        assertEquals("Schaal 1 ingesteld: 100 px = 500 m", msg)
        assertEquals(ConstructionTool.DRAW, e.state.tool)
        assertTrue(e.state.pendingScalePoints.isEmpty())
        assertEquals(5.0, e.state.scales.single().metersPerPixel, 1e-9)
    }

    @Test fun invalid_scale_is_rejected() {
        val e = ConstructionEditor()
        e.addScalePoint(pt(0, 0))
        e.addScalePoint(pt(0.5, 0)) // too close to the start: ignored
        assertEquals(1, e.state.pendingScalePoints.size)
        assertNull(e.confirmScale("x", 10.0))
        e.addScalePoint(pt(50, 0))
        assertNull(e.confirmScale("x", 0.0))
        assertTrue(e.state.scales.isEmpty())
    }

    @Test fun freehand_curve_traced_in_small_steps_keeps_its_shape() {
        // Quarter circle, radius 100, traced in ~1 px steps with a 5 px tolerance.
        val e = ConstructionEditor()
        val steps = 160
        fun at(i: Int): ImagePoint {
            val a = Math.PI / 2 * i / steps
            return pt(100 * Math.cos(a), 100 * Math.sin(a))
        }
        e.beginStroke(at(0))
        for (i in 1..steps) e.extendStroke(at(i), tolerance = 5f)
        val p = e.state.paths.single()
        assertTrue(p.points.size > 3, "points: ${p.points.size}")
        // True arc length 157.08; the simplified polyline stays within 2%.
        assertEquals(157.08f, p.pixelLength(), 157.08f * 0.02f)
    }

    @Test fun freehand_stroke_continues_from_the_path_end() {
        val e = ConstructionEditor()
        e.addPoint(pt(0, 0))
        e.addPoint(pt(10, 0))
        e.beginStroke(pt(10, 0))
        e.extendStroke(pt(20, 0), tolerance = 2f)
        e.extendStroke(pt(20, 10), tolerance = 2f)
        assertEquals(listOf(pt(0, 0), pt(10, 0), pt(20, 0), pt(20, 10)), e.state.paths.single().points)
    }

    @Test fun at_most_five_scales() {
        val e = ConstructionEditor()
        repeat(5) {
            assertNull(e.setTool(ConstructionTool.SCALE))
            e.addScalePoint(pt(0, 0))
            e.addScalePoint(pt(100, 0))
            e.confirmScale("", 10.0)
        }
        assertEquals(listOf("Schaal 1", "Schaal 2", "Schaal 3", "Schaal 4", "Schaal 5"), e.state.scales.map { it.name })
        assertTrue(e.setTool(ConstructionTool.SCALE)!!.contains("maximaal 5"))
        assertEquals(ConstructionTool.DRAW, e.state.tool)
    }

    @Test fun second_scale_applies_to_new_paths() {
        val e = ConstructionEditor()
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0)); e.confirmScale("A", 100.0)
        e.addPoint(pt(0, 0)); e.addPoint(pt(100, 0))
        val first = e.state.paths.single()
        assertEquals(e.state.scales[0].id, first.scaleId)
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0))
        assertEquals("B ingesteld: 100 px = 200 m. Nieuwe paden gebruiken deze.", e.confirmScale("B", 200.0))
        assertNull(e.state.selectedPathId)
        e.addPoint(pt(0, 0)); e.addPoint(pt(100, 0))
        val second = e.state.paths[1]
        assertEquals(e.state.scales[1].id, second.scaleId)
        assertEquals(100.0, Construction.length(first, e.state.scales), 1e-6)
        assertEquals(200.0, Construction.length(second, e.state.scales), 1e-6)
    }

    @Test fun path_scale_change_reports_message() {
        val e = ConstructionEditor()
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0)); e.confirmScale("A", 100.0)
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0)); e.confirmScale("B", 200.0)
        val p = e.newPath()
        val a = e.state.scales[0].id
        assertEquals("${p.name} wordt nu gemeten met A", e.setPathScale(p.id, a))
        assertNull(e.setPathScale(p.id, a))
    }

    @Test fun removing_scale_falls_back_to_first() {
        val e = ConstructionEditor()
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0)); e.confirmScale("A", 100.0)
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0)); e.confirmScale("B", 200.0)
        e.addPoint(pt(0, 0)); e.addPoint(pt(100, 0))
        val b = e.state.scales[1].id
        e.removeScale(b)
        assertNull(e.state.paths.single().scaleId)
        assertEquals(100.0, Construction.length(e.state.paths.single(), e.state.scales), 1e-6)
    }

    @Test fun selecting_path_activates_its_scale() {
        val e = ConstructionEditor()
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0)); e.confirmScale("A", 100.0)
        val p = e.newPath()
        e.addPoint(pt(0, 0)); e.addPoint(pt(10, 0))
        e.addScalePoint(pt(0, 0)); e.addScalePoint(pt(100, 0)); e.confirmScale("B", 200.0)
        assertEquals(e.state.scales[1].id, e.state.activeScale?.id)
        e.selectPath(p.id)
        assertEquals(e.state.scales[0].id, e.state.activeScale?.id)
    }

    @Test fun hit_tests_prefer_selected_path() {
        val e = ConstructionEditor()
        e.addPoint(pt(0, 0)); e.addPoint(pt(100, 0))
        val first = e.state.paths[0].id
        e.newPath()
        e.addPoint(pt(0, 2)); e.addPoint(pt(100, 2))
        val second = e.state.paths[1].id
        assertEquals(PointRef(second, 0), e.pointAt(pt(0, 0), 5f))
        e.selectPath(first)
        assertEquals(PointRef(first, 0), e.pointAt(pt(0, 2), 5f))
        assertEquals(first, e.pathAt(pt(50, 0.5), 5f)?.id)
        assertNull(e.pathAt(pt(50, 50), 5f))
    }

    @Test fun moving_a_point_is_one_undo_step() {
        val e = ConstructionEditor()
        e.addPoint(pt(0, 0)); e.addPoint(pt(10, 0))
        val ref = e.pointAt(pt(10, 0), 1f)!!
        e.beginMovePoint(ref)
        e.movePoint(ref, pt(20, 0))
        e.movePoint(ref, pt(30, 0))
        assertEquals(pt(30, 0), e.state.paths.single().points[1])
        e.undo()
        assertEquals(pt(10, 0), e.state.paths.single().points[1])
    }

    @Test fun drawing_on_hidden_selected_path_makes_it_visible() {
        val e = ConstructionEditor()
        e.addPoint(pt(0, 0))
        val id = e.state.paths.single().id
        e.toggleVisible(id)
        assertFalse(e.state.paths.single().visible)
        e.addPoint(pt(1, 0))
        assertTrue(e.state.paths.single().visible)
    }

    @Test fun delete_all_can_be_undone() {
        val e = ConstructionEditor()
        e.addPoint(pt(0, 0))
        e.newPath()
        e.deleteAllPaths()
        assertTrue(e.state.paths.isEmpty())
        e.undo()
        assertEquals(2, e.state.paths.size)
    }

    @Test fun hint_follows_tool() {
        val e = ConstructionEditor()
        assertTrue(e.hint().startsWith("Raak aan"))
        e.setTool(ConstructionTool.SCALE)
        assertTrue(e.hint().contains("BEGIN"))
        e.addScalePoint(pt(0, 0))
        assertTrue(e.hint().contains("EINDE"))
    }
}
