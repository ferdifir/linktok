package com.ferdifir.linktok

import android.content.Context
import android.graphics.*
import android.view.View
import java.time.LocalDate

/** Called on the service main thread, before popup filters and thresholds. */
object LiveStats {
    private fun store(context: Context) = context.getSharedPreferences("live_stats", 0)

    fun record(context: Context, event: LiveEvent) {
        val today = LocalDate.now().toEpochDay()
        val type = event.type
        if (type !in listOf("room", "like", "gift")) return
        val prefs = store(context)
        val key = "$today/$type"
        val previous = prefs.getLong(key, 0)
        val next = when (type) {
            "room" -> maxOf(previous, event.count.toLong())
            "gift" -> previous + event.count.coerceAtLeast(1)
            else -> previous + event.count.coerceAtLeast(0)
        }
        if (next == previous) return
        val edit = prefs.edit().putLong(key, next)
        if (!prefs.contains(key)) {
            prefs.all.keys.filter { (it.substringBefore('/').toLongOrNull() ?: today) < today - 6 }
                .forEach { edit.remove(it) }
        }
        edit.apply()
    }

    fun week(context: Context, type: String): List<Long> {
        val today = LocalDate.now().toEpochDay()
        return (6 downTo 0).map { store(context).getLong("${today - it}/$type", 0) }
    }
}

class WeekChart(context: Context, private val data: List<Long>) : View(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val dp = resources.displayMetrics.density
        val top = data.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val step = (width - 32 * dp) / 6f
        val baseline = height - 25 * dp
        val line = Path()
        val today = LocalDate.now()
        pen.textAlign = Paint.Align.CENTER
        pen.textSize = 11 * resources.displayMetrics.scaledDensity
        pen.color = 0xff565271.toInt()
        data.forEachIndexed { i, n ->
            val x = 16 * dp + step * i
            val y = baseline - (baseline - 12 * dp) * n / top
            if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
            canvas.drawText(today.minusDays(6L - i).dayOfMonth.toString(), x, height - 4 * dp, pen)
        }
        pen.color = 0xff7324eb.toInt()
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = 2.5f * dp
        canvas.drawPath(line, pen)
        line.lineTo(width - 16 * dp, baseline)
        line.lineTo(16 * dp, baseline)
        line.close()
        pen.style = Paint.Style.FILL
        pen.shader = LinearGradient(0f, 0f, 0f, baseline, 0x777324eb, 0x007324eb, Shader.TileMode.CLAMP)
        canvas.drawPath(line, pen)
        pen.shader = null
    }
}
