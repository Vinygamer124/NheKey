package com.alex.nhekey

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** A small picture of one keyboard layout. An all-empty layout is the handwriting pad. */
class Preview(context: Context, private val rows: List<String>) : View(context) {
  private val d = resources.displayMetrics.density
  private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

  override fun onDraw(c: Canvas) {
    p.style = Paint.Style.FILL; p.color = 0xFF202124.toInt()
    c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 14 * d, 14 * d, p)
    val lines = rows.size + 1 // letters and the bottom row
    val h = (height - 8 * d) / lines
    fun key(x: Float, y: Float, w: Float, label: String, color: Int = 0xFF4A4B4F.toInt()) {
      p.color = color; c.drawRoundRect(x + 1.5f * d, y + 2 * d, x + w - 1.5f * d, y + h - 2 * d, 5 * d, 5 * d, p)
      p.color = -1; p.textSize = minOf(14 * d, w * .65f); c.drawText(label, x + w / 2, y + h / 2 - (p.ascent() + p.descent()) / 2, p)
    }
    val full = width - 8 * d
    if (rows.all { it.isEmpty() }) {
      p.color = -1; p.style = Paint.Style.STROKE; p.strokeWidth = 3 * d; p.strokeCap = Paint.Cap.ROUND
      val x = width / 2f; val mid = 4 * d + h * rows.size / 2
      c.drawPath(Path().apply { moveTo(x - 30 * d, mid - 14 * d); lineTo(x + 30 * d, mid - 16 * d)
        moveTo(x, mid - 28 * d); quadTo(x, mid + 10 * d, x - 28 * d, mid + 28 * d)
        moveTo(x, mid); quadTo(x + 8 * d, mid + 18 * d, x + 30 * d, mid + 26 * d) }, p)
      p.style = Paint.Style.FILL
    } else {
      val unit = full / maxOf(10, rows.maxOf { it.length })
      rows.forEachIndexed { r, row ->
        val start = (width - row.length * unit) / 2
        row.forEachIndexed { i, ch -> key(start + i * unit, 4 * d + r * h, unit, ch.toString()) }
      }
    }
    var x = 4 * d
    listOf("?123" to 1.6f, "," to 1f, "" to 4.8f, "." to 1f, "↵" to 1.6f).forEach { (label, w) ->
      key(x, 4 * d + rows.size * h, full * w / 10, label, if (label == "↵") 0xFF0A7CFF.toInt() else 0xFF4A4B4F.toInt())
      x += full * w / 10
    }
  }
}
