package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Route construction: measuring routes drawn on a photo of a map. Coordinates are image pixels.
 */

/** A point in image pixels. */
@Serializable
data class ImagePoint(val x: Float, val y: Float) {
    fun distanceTo(o: ImagePoint): Float = hypot(x - o.x, y - o.y)
}

/** A named colour of the route palette; [argb] is a packed 0xAARRGGBB colour. */
data class NamedColor(val name: String, val argb: Long)

/** One drawn route. [scaleId] null (or an unknown id) means: measured with the first scale. */
@Serializable
data class MeasurePath(
    val id: Long,
    val name: String,
    val argb: Long,
    val points: List<ImagePoint> = emptyList(),
    val visible: Boolean = true,
    val scaleId: Long? = null,
) {
    /** Measurable once it has a start and an end. */
    val isMeasurable: Boolean get() = points.size >= 2

    /** Polyline length in image pixels. */
    fun pixelLength(): Float {
        var sum = 0f
        for (i in 1 until points.size) sum += points[i].distanceTo(points[i - 1])
        return sum
    }
}

/** A scale taken from the map's scale bar: [start] to [end] (image pixels) is [meters] in reality. */
@Serializable
data class ScaleCalibration(
    val id: Long,
    val name: String,
    val start: ImagePoint,
    val end: ImagePoint,
    val meters: Double,
) {
    val metersPerPixel: Double get() = meters / start.distanceTo(end).toDouble()
}

/** Position of a path among all measurable paths, compared with the shortest one. */
data class Ranking(
    val rank: Int,
    val diff: Double,
    val diffPercent: Double,
    val isShortest: Boolean,
    val isLongest: Boolean,
)

object Construction {
    const val MAX_SCALES = 5

    val PALETTE: List<NamedColor> = listOf(
        NamedColor("Rood", 0xFFE53935),
        NamedColor("Blauw", 0xFF1E88E5),
        NamedColor("Groen", 0xFF43A047),
        NamedColor("Oranje", 0xFFFB8C00),
        NamedColor("Paars", 0xFF8E24AA),
        NamedColor("Roze", 0xFFD81B60),
        NamedColor("Cyaan", 0xFF00ACC1),
        NamedColor("Bruin", 0xFF6D4C41),
        NamedColor("Limoen", 0xFFC0CA33),
        NamedColor("Marine", 0xFF283593),
    )

    /** The scale a path is measured with: its own scale, else the first one; null without scales. */
    fun scaleFor(path: MeasurePath, scales: List<ScaleCalibration>): ScaleCalibration? =
        scales.firstOrNull { it.id == path.scaleId } ?: scales.firstOrNull()

    /** Length in meters, or in image pixels when there is no scale at all. */
    fun length(path: MeasurePath, scales: List<ScaleCalibration>): Double {
        val px = path.pixelLength().toDouble()
        val scale = scaleFor(path, scales) ?: return px
        return px * scale.metersPerPixel
    }

    /** Length label: meters/kilometers with a scale, otherwise pixels. */
    fun lengthLabel(path: MeasurePath, scales: List<ScaleCalibration>): String {
        val l = length(path, scales)
        return if (scales.isEmpty()) pixels(l) else meters(l)
    }

    /** ">= 1000 m": "1.23 km"; ">= 100 m": "123 m"; else "12.3 m". */
    fun meters(m: Double): String = when {
        abs(m) >= 1000.0 -> String.format(Locale.US, "%.2f km", m / 1000.0)
        abs(m) >= 100.0 -> String.format(Locale.US, "%.0f m", m)
        else -> String.format(Locale.US, "%.1f m", m)
    }

    fun pixels(px: Double): String = String.format(Locale.US, "%.0f px", px)

    /** Difference with the shortest path, e.g. "+120 m (+4.2%)". */
    fun diffLabel(r: Ranking, hasScale: Boolean): String =
        "+" + (if (hasScale) meters(r.diff) else pixels(r.diff)) +
            String.format(Locale.US, " (+%.1f%%)", r.diffPercent)

    /** Ranks all measurable paths (hidden ones included) by length, shortest first. */
    fun ranking(paths: List<MeasurePath>, scales: List<ScaleCalibration>): Map<Long, Ranking> {
        val sorted = paths.filter { it.isMeasurable }
            .map { it to length(it, scales) }
            .sortedBy { it.second }
        if (sorted.isEmpty()) return emptyMap()
        val shortest = sorted.first().second
        val longest = sorted.last().second
        return sorted.mapIndexed { i, (p, len) ->
            val diff = len - shortest
            p.id to Ranking(
                rank = i + 1,
                diff = diff,
                diffPercent = if (shortest > 0) diff / shortest * 100 else 0.0,
                isShortest = len == shortest,
                isLongest = sorted.size > 1 && len == longest && longest != shortest,
            )
        }.toMap()
    }

    /** Distance from [p] to the segment [a]-[b]. */
    fun distanceToSegment(p: ImagePoint, a: ImagePoint, b: ImagePoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        if (len2 == 0f) return p.distanceTo(a)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / len2).coerceIn(0f, 1f)
        return p.distanceTo(ImagePoint(a.x + t * dx, a.y + t * dy))
    }

    /** Distance from [p] to a polyline; a single point counts as a polyline of one point. */
    fun distanceToPolyline(p: ImagePoint, points: List<ImagePoint>): Float = when (points.size) {
        0 -> Float.POSITIVE_INFINITY
        1 -> p.distanceTo(points[0])
        else -> (1 until points.size).minOf { distanceToSegment(p, points[it - 1], points[it]) }
    }

    /**
     * Ramer-Douglas-Peucker simplification: keeps the end points and every point that deviates more
     * than [tolerance] from the simplified line. Fewer than 3 points are returned unchanged.
     */
    fun simplify(points: List<ImagePoint>, tolerance: Float): List<ImagePoint> {
        if (points.size < 3) return points
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.size - 1] = true
        val stack = ArrayDeque<Pair<Int, Int>>()
        stack.addLast(0 to points.size - 1)
        while (stack.isNotEmpty()) {
            val (from, to) = stack.removeLast()
            var maxD = 0f
            var maxI = -1
            for (i in from + 1 until to) {
                val d = distanceToSegment(points[i], points[from], points[to])
                if (d > maxD) {
                    maxD = d
                    maxI = i
                }
            }
            if (maxI != -1 && maxD > tolerance) {
                keep[maxI] = true
                stack.addLast(from to maxI)
                stack.addLast(maxI to to)
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }
}
