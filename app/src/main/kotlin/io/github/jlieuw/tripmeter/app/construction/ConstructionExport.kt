package io.github.jlieuw.tripmeter.app.construction

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import io.github.jlieuw.tripmeter.engine.Construction
import io.github.jlieuw.tripmeter.engine.MeasurePath
import io.github.jlieuw.tripmeter.engine.ScaleCalibration
import kotlin.math.max

/**
 * Renders the map with the visible paths, a length label at the end of each path, and below the
 * map a legend of the measurable visible paths, shortest first.
 */
object ConstructionExport {
    fun render(map: Bitmap, paths: List<MeasurePath>, scales: List<ScaleCalibration>): Bitmap {
        val unit = max(map.width, map.height) / 1000f
        val text = max(14f, 18f * unit)
        val lineHeight = text * 1.7f
        val ranking = Construction.ranking(paths, scales)
        val legend = paths.filter { it.visible && it.isMeasurable }.sortedBy { Construction.length(it, scales) }
        val legendHeight = if (legend.isEmpty()) 0 else ((legend.size + 1) * lineHeight + text * 2).toInt()

        val out = Bitmap.createBitmap(map.width, map.height + legendHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(map, 0f, 0f, null)

        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(3f, unit * 4f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = text
            typeface = Typeface.DEFAULT_BOLD
        }

        val placed = mutableListOf<RectF>()
        for (p in paths) {
            if (!p.visible || p.points.isEmpty()) continue
            val color = p.argb.toInt()
            line.color = color
            fill.color = color
            val path = Path()
            p.points.forEachIndexed { i, pt -> if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y) }
            canvas.drawPath(path, line)
            val start = p.points.first()
            canvas.drawCircle(start.x, start.y, line.strokeWidth * 1.6f, fill)
            if (!p.isMeasurable) continue

            // Length label next to the end point, kept inside the image and clear of earlier labels.
            val end = p.points.last()
            val s = Construction.lengthLabel(p, scales)
            val pad = 0.6f * text
            val w = label.measureText(s)
            val left = (end.x + pad).coerceAtMost(map.width - w - pad).coerceAtLeast(0f)
            val top = (end.y - text * 2f).coerceAtLeast(0f)
            val box = RectF(left, top, left + w + pad, top + 1.4f * text)
            var guard = 0
            while (placed.any { RectF.intersects(it, box) } && guard++ < 50) {
                if (box.top - box.height() - 4f >= 0f) box.offset(0f, -(box.height() + 4f))
                else box.offset(box.width() + 4f, 0f)
            }
            placed += box
            val r = 0.3f * text
            canvas.drawRoundRect(box, r, r, fill)
            label.color = android.graphics.Color.WHITE
            canvas.drawText(s, box.left + r, box.top + 1.05f * text, label)
        }

        if (legend.isNotEmpty()) {
            var y = map.height + text * 2f
            label.color = android.graphics.Color.BLACK
            canvas.drawText(
                if (scales.isEmpty()) "Paden, kortste eerst (lengtes in beeldpixels)" else "Paden, kortste eerst",
                text, y, label,
            )
            for (p in legend) {
                y += lineHeight
                val r = ranking[p.id] ?: continue
                fill.color = p.argb.toInt()
                canvas.drawRect(text, y - 0.75f * text, text * 3f, y - 0.25f * text, fill)
                val diff = if (r.isShortest) "kortste" else Construction.diffLabel(r, scales.isNotEmpty())
                val scaleName = if (scales.size > 1) ", " + Construction.scaleFor(p, scales)?.name else ""
                label.color = android.graphics.Color.BLACK
                canvas.drawText(
                    "${r.rank}. ${p.name}: ${Construction.lengthLabel(p, scales)}  ($diff$scaleName)",
                    text * 3.6f, y, label,
                )
            }
        }
        return out
    }
}
