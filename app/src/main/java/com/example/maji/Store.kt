package com.example.maji

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class Store(c: Context) {
    val p = c.getSharedPreferences("maji", Context.MODE_PRIVATE)
    fun day(ago: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DATE, -ago) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
    fun water(ago: Int = 0) = p.getInt("w_" + day(ago), 0)
    fun steps(ago: Int = 0) = p.getInt("s_" + day(ago), 0)
    val weight get() = p.getInt("kg", 60)
    val goal get() = p.getInt("goal", 0).takeIf { it > 0 } ?: (weight * 35)
    fun add(ml: Int) = p.edit().putInt("w_" + day(0), (water() + ml).coerceAtLeast(0)).putInt("last", ml).apply()
    fun undo() {
        val last = p.getInt("last", 0)
        p.edit().putInt("w_" + day(0), (water() - last).coerceAtLeast(0)).putInt("last", 0).apply()
    }
    // Monday = 0
    private val today get() = (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7
    fun thisWeek() = List(7) { if (it <= today) water(today - it) else 0 }
    fun lastWeek() = List(7) { water(today + 7 - it) }
    fun weekSteps() = (0..today).sumOf { steps(it) }
    fun streak(): Int {
        var i = if (water() >= goal) 0 else 1
        var n = 0
        while (water(i) >= goal) { n++; i++ }
        return n
    }
    fun summary(): String {
        val w = thisWeek().take(today + 1)
        val last = lastWeek().sum()
        return "This week: ${w.sum()} ml\nLast week: $last ml\nDaily average: ${w.sum() / w.size} ml\n" +
            "Best day: ${w.maxOrNull()} ml\nDaily goal: $goal ml\nSteps this week: ${weekSteps()}"
    }
    // "HH:mm|1" = on
    var times: List<String>
        get() = p.getStringSet("times", null)?.sorted()
            ?: listOf("07:30|1", "09:30|1", "11:30|1", "13:30|1", "15:30|1", "17:30|1", "19:30|1")
        set(v) = p.edit().putStringSet("times", v.toSet()).apply()
}
