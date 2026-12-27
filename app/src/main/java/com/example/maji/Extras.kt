package com.example.maji

import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.text.InputType
import android.util.AttributeSet
import android.view.View
import android.widget.EditText

val Store.stepGoal get() = p.getInt("stepgoal", 6000)

fun Store.badges(): String {
    var run = 0
    var best = 0
    for (i in 89 downTo 0) {
        run = if (water(i) >= goal) run + 1 else 0
        best = maxOf(best, run)
    }
    fun badge(ok: Boolean, name: String) = (if (ok) "\uD83C\uDFC5 " else "\uD83D\uDD12 ") + name
    return listOf(
        badge((0..89).any { water(it) > 0 }, "First drop"),
        badge(best >= 1, "Water goal reached"),
        badge(best >= 3, "3 days in a row"),
        badge(best >= 7, "7 days in a row"),
        badge((0..89).any { steps(it) >= stepGoal }, "Step goal reached"),
        badge((0..89).any { steps(it) >= 10000 }, "10,000 steps in a day")
    ).joinToString("\n")
}

fun Context.showHistory(s: Store) {
    val rows = Array(14) { "${s.day(it)}:  ${s.water(it)} ml,  ${s.steps(it)} steps" }
    AlertDialog.Builder(this).setTitle("Tap a day to edit").setItems(rows) { _, i -> editDay(s, i) }
        .setNegativeButton("Close", null).show()
}

private fun Context.editDay(s: Store, ago: Int) {
    val input = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; setText(s.water(ago).toString()) }
    fun save(ml: Int) {
        s.p.edit().putInt("w_" + s.day(ago), ml).putInt("last", 0).apply()
        showHistory(s)
    }
    AlertDialog.Builder(this).setTitle("Water on ${s.day(ago)} (ml)").setView(input)
        .setPositiveButton("Save") { _, _ -> input.text.toString().toIntOrNull()?.takeIf { it in 0..10000 }?.let { save(it) } }
        .setNeutralButton("Delete") { _, _ -> save(0) }
        .setNegativeButton("Cancel", null).show()
}

class StepChartView(c: Context, a: AttributeSet?) : View(c, a) {
    override fun onDraw(cv: Canvas) {
        val s = Store(context)
        val data = (6 downTo 0).map { s.steps(it) }
        val top = maxOf(s.stepGoal, data.maxOrNull() ?: 0) * 1.2f
        val slot = width / 7f
        val base = height * 0.85f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = width / 32f }
        data.forEachIndexed { i, v ->
            val x = slot * i
            val y = base - base * v / top
            p.color = Color.parseColor("#1E7BFF")
            cv.drawRect(x + slot * 0.25f, y, x + slot * 0.75f, base, p)
            p.color = Color.parseColor("#60708A")
            cv.drawText("$v", x + slot / 2, y - 6, p)
            cv.drawText(s.day(6 - i).substring(5), x + slot / 2, height * 0.96f, p)
        }
        p.color = Color.parseColor("#F59E0B")
        p.strokeWidth = 3f
        val gy = base - base * s.stepGoal / top
        cv.drawLine(0f, gy, width.toFloat(), gy, p)
    }
}
