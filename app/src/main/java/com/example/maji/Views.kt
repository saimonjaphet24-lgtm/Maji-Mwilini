package com.example.maji

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

private fun paint(c: String, size: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.parseColor(c); textSize = size; textAlign = Paint.Align.CENTER
}

class RingView(c: Context, a: AttributeSet?) : View(c, a) {
    private var ml = 0
    private var goal = 1
    fun set(m: Int, g: Int) { ml = m; goal = g; invalidate() }
    var bottle = false
        set(v) { field = v; invalidate() }

    private fun drawBottle(cv: Canvas) {
        val x = width / 2f
        val h = height.toFloat()
        val w = h * 0.22f
        val shape = Path().apply {
            addRoundRect(x - w, h * 0.18f, x + w, h * 0.82f, w * 0.4f, w * 0.4f, Path.Direction.CW)
        }
        cv.drawPath(shape, paint("#DCEAFD"))
        cv.save()
        cv.clipPath(shape)
        val level = h * 0.82f - h * 0.64f * minOf(1f, ml.toFloat() / goal)
        cv.drawRect(x - w, level, x + w, h * 0.82f, paint("#7CB9FF"))
        cv.restore()
        cv.drawRoundRect(x - w * 0.4f, h * 0.08f, x + w * 0.4f, h * 0.17f, 10f, 10f, paint("#1E7BFF"))
        cv.drawText("$ml ml", x, h * 0.52f, paint("#0E1F3D", w * 0.45f).apply { isFakeBoldText = true })
        cv.drawText("of $goal ml  (${100 * ml / goal}%)", x, h * 0.93f, paint("#60708A", h * 0.055f))
    }

    override fun onDraw(cv: Canvas) {
        if (bottle) { drawBottle(cv); return }
        val x = width / 2f
        val y = height / 2f
        val r = minOf(x, y) * 0.85f
        val ring = paint("#DCEAFD").apply { style = Paint.Style.STROKE; strokeWidth = r * 0.17f; strokeCap = Paint.Cap.ROUND }
        cv.drawCircle(x, y, r, ring)
        ring.color = Color.parseColor("#1E7BFF")
        if (ml > 0) cv.drawArc(x - r, y - r, x + r, y + r, -90f, minOf(360f, 360f * ml / goal), false, ring)
        cv.drawText("$ml ml", x, y, paint("#0E1F3D", r * 0.3f).apply { isFakeBoldText = true })
        cv.drawText("of $goal ml  (${100 * ml / goal}%)", x, y + r * 0.22f, paint("#60708A", r * 0.12f))
        cv.drawText("${maxOf(0, goal - ml)} ml remaining", x, y + r * 0.42f, paint("#1E7BFF", r * 0.11f))
    }
}

fun drawChart(cv: Canvas, w: Float, h: Float, now: List<Int>, old: List<Int>, goal: Int) {
    val top = maxOf(goal, now.maxOrNull() ?: 0, old.maxOrNull() ?: 0) * 1.15f
    val base = h * 0.82f
    val slot = w / 7
    val text = paint("#60708A", w / 30)
    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { i, d ->
        val x = slot * i
        fun bar(v: Int, from: Float, color: String) =
            cv.drawRoundRect(x + slot * from, base - base * v / top, x + slot * (from + 0.3f), base, 8f, 8f, paint(color))
        bar(old[i], 0.17f, "#B5D3F5")
        bar(now[i], 0.53f, "#1E7BFF")
        cv.drawText(d, x + slot / 2, h * 0.9f, text)
    }
    val gy = base - base * goal / top
    cv.drawLine(0f, gy, w, gy, paint("#F59E0B").apply { strokeWidth = 3f })
    cv.drawText("Light = last week, dark = this week, line = goal", w / 2, h * 0.98f, text)
}

class ChartView(c: Context, a: AttributeSet?) : View(c, a) {
    override fun onDraw(cv: Canvas) {
        val s = Store(context)
        drawChart(cv, width.toFloat(), height.toFloat(), s.thisWeek(), s.lastWeek(), s.goal)
    }
}
