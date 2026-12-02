package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class LabelLayoutTest {
    private fun overlap(a: LabelBox, b: LabelBox) =
        a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h

    private fun assertNoOverlap(boxes: List<LabelBox>) {
        for (i in boxes.indices) for (j in i + 1 until boxes.size) assertFalse(overlap(boxes[i], boxes[j]), "$i overlaps $j: $boxes")
    }

    @Test fun separate_boxes_stay_put() {
        val boxes = listOf(LabelBox(0f, 0f, 50f, 20f), LabelBox(100f, 0f, 50f, 20f))
        assertEquals(boxes, LabelLayout.avoidOverlap(boxes, gap = 4f, maxY = 500f))
    }

    @Test fun identical_boxes_stack_below() {
        val out = LabelLayout.avoidOverlap(listOf(LabelBox(10f, 10f, 50f, 20f), LabelBox(10f, 10f, 60f, 20f)), gap = 4f, maxY = 500f)
        assertEquals(10f, out[0].y)
        assertEquals(34f, out[1].y)
        assertNoOverlap(out)
    }

    @Test fun partial_overlap_resolved() {
        val out = LabelLayout.avoidOverlap(listOf(LabelBox(10f, 10f, 80f, 20f), LabelBox(50f, 18f, 80f, 20f)), gap = 4f, maxY = 500f)
        assertNoOverlap(out)
        assertEquals(50f, out[1].x) // only moved vertically
    }

    @Test fun three_at_one_point_all_separate() {
        val b = LabelBox(10f, 10f, 50f, 20f)
        assertNoOverlap(LabelLayout.avoidOverlap(listOf(b, b, b), gap = 4f, maxY = 500f))
    }

    @Test fun near_bottom_goes_above() {
        val out = LabelLayout.avoidOverlap(listOf(LabelBox(10f, 470f, 50f, 20f), LabelBox(10f, 470f, 50f, 20f)), gap = 4f, maxY = 500f)
        assertNoOverlap(out)
        assertEquals(446f, out[1].y)
    }
}
