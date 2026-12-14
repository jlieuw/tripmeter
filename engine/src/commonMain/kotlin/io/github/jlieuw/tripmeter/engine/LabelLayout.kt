package io.github.jlieuw.tripmeter.engine

/** A label rectangle in screen pixels (top-left [x], [y], size [w] × [h]). */
data class LabelBox(val x: Float, val y: Float, val w: Float, val h: Float) {
    fun overlaps(o: LabelBox): Boolean = x < o.x + o.w && o.x < x + w && y < o.y + o.h && o.y < y + h
}

object LabelLayout {
    /**
     * Places [boxes] in order without overlap by moving later ones vertically only: below the label
     * they collide with, or, when that would go past [maxY], above it. Earlier boxes win their spot.
     * Labels of paths that end at the same point (e.g. two routes to B) thereby stack instead of hiding
     * each other.
     */
    fun avoidOverlap(boxes: List<LabelBox>, gap: Float, maxY: Float): List<LabelBox> {
        val placed = mutableListOf<LabelBox>()
        for (b in boxes) {
            placed += place(b, placed, gap, maxY, down = true) ?: place(b, placed, gap, maxY, down = false) ?: b
        }
        return placed
    }

    /** Moves [b] down (or up) past colliding boxes; null when it runs out of room on that side. */
    private fun place(b: LabelBox, placed: List<LabelBox>, gap: Float, maxY: Float, down: Boolean): LabelBox? {
        var cur = b
        repeat(placed.size + 1) {
            val hit = placed.firstOrNull { it.overlaps(cur) } ?: return cur
            cur = cur.copy(y = if (down) hit.y + hit.h + gap else hit.y - cur.h - gap)
            if (cur.y < 0f || cur.y + cur.h > maxY) return null
        }
        return if (placed.any { it.overlaps(cur) }) null else cur
    }
}
