package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SavedConstructionTest {
    private fun pt(x: Number, y: Number) = ImagePoint(x.toFloat(), y.toFloat())
    private val scale = ScaleCalibration(3, "Schaal 1", pt(0, 0), pt(100, 0), 50.0)
    private val red = MeasurePath(1, "Rood", 0xFFE53935, listOf(pt(0, 0), pt(300, 0)), scaleId = 3)
    private val blue = MeasurePath(2, "Blauw", 0xFF1E88E5, listOf(pt(0, 0), pt(100, 0)), visible = false)
    private val saved = SavedConstruction("Rit", 1000, 2000, listOf(red, blue), listOf(scale), activeScaleId = 3)

    @Test fun json_round_trip() {
        val json = Json { ignoreUnknownKeys = true }
        val text = json.encodeToString(SavedConstruction.serializer(), saved)
        assertEquals(saved, json.decodeFromString(SavedConstruction.serializer(), text))
    }

    @Test fun shortest_names_the_shortest_path_with_its_length() {
        assertEquals("Blauw" to "50.0 m", saved.shortest())
        assertNull(saved.copy(paths = listOf(red.copy(points = listOf(pt(0, 0))))).shortest())
    }

    @Test fun load_replaces_work_clears_undo_and_starts_in_move() {
        val e = ConstructionEditor()
        e.newPath()
        e.load(saved.paths, saved.scales, saved.activeScaleId)
        assertEquals(listOf(red, blue), e.state.paths)
        assertEquals(listOf(scale), e.state.scales)
        assertEquals(3L, e.state.activeScale?.id)
        assertEquals(ConstructionTool.MOVE, e.state.tool)
        assertNull(e.state.selectedPathId)
        assertFalse(e.state.canUndo)
    }

    @Test fun ids_after_load_do_not_clash() {
        val e = ConstructionEditor()
        e.load(saved.paths, saved.scales, saved.activeScaleId)
        val p = e.newPath()
        assertEquals(4L, p.id)
    }

    @Test fun load_ignores_an_unknown_active_scale() {
        val e = ConstructionEditor()
        e.load(emptyList(), listOf(scale), activeScaleId = 99)
        assertNull(e.state.activeScaleId)
        assertEquals(3L, e.state.activeScale?.id) // falls back to the first scale
    }

    @Test fun only_drawn_work_counts_as_a_change() {
        val e = ConstructionEditor()
        e.load(saved.paths, saved.scales, saved.activeScaleId)
        e.setTool(ConstructionTool.DRAW)
        e.selectPath(1)
        assertFalse(saved.differsFrom(e.state))
        e.addPoint(pt(400, 0))
        assertTrue(saved.differsFrom(e.state))
        val updated = saved.withWork(e.state, 5000)
        assertFalse(updated.differsFrom(e.state))
        assertEquals(5000L, updated.updatedAtMs)
        assertEquals(1000L, updated.createdAtMs)
    }
}
