package com.example.maji

import android.Manifest
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.maji.databinding.ActivityMainBinding
import java.io.File

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private lateinit var s: Store
    private val watch = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }
    private val ask = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { startSteps() }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        s = Store(this)
        val ids = listOf(R.id.home, R.id.insights, R.id.reminders, R.id.settings)
        b.nav.setOnItemSelectedListener { b.pages.displayedChild = ids.indexOf(it.itemId); refresh(); true }
        for (i in 0 until b.quick.childCount) b.quick.getChildAt(i).setOnClickListener { s.add((it.tag as String).toInt()) }
        b.custom.setOnClickListener { customAmount() }
        b.undo.setOnClickListener { s.undo() }
        b.share.setOnClickListener { sharePdf() }
        b.history.setOnClickListener { showHistory(s) }
        setupSettings()
        b.style.setOnClickListener { s.p.edit().putBoolean("bottle", !s.p.getBoolean("bottle", false)).apply() }
        b.addTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                val t = "%02d:%02d".format(h, m)
                s.times = s.times.filterNot { it.startsWith(t) } + "$t|1"
                Reminder.schedule(this); showTimes()
            }, 8, 0, true).show()
        }
        b.name.setText(s.p.getString("name", ""))
        b.weight.setText(s.weight.toString())
        b.stepGoal.setText(s.stepGoal.toString())
        b.save.setOnClickListener {
            val kg = b.weight.text.toString().toIntOrNull()
            if (kg == null || kg !in 20..250) b.weight.error = "20 - 250 kg"
            else {
                b.stepGoal.text.toString().toIntOrNull()?.takeIf { it in 500..50000 }?.let { s.p.edit().putInt("stepgoal", it).apply() }
                val g = b.waterGoal.text.toString().toIntOrNull()?.coerceIn(1000, 5000) ?: 0
                s.p.edit().putInt("goal", g).apply()
                if (g > 0) b.waterGoal.setText(g.toString())
                s.p.edit().putInt("kg", kg).putString("name", b.name.text.toString().trim()).apply()
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            }
        }
        showTimes()
        Reminder.schedule(this)
        val need = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 29) need += Manifest.permission.ACTIVITY_RECOGNITION
        if (Build.VERSION.SDK_INT >= 33) need += Manifest.permission.POST_NOTIFICATIONS
        ask.launch(need.toTypedArray())
    }

    override fun onResume() { super.onResume(); s.p.registerOnSharedPreferenceChangeListener(watch); refresh() }
    override fun onPause() { s.p.unregisterOnSharedPreferenceChangeListener(watch); super.onPause() }

    private fun startSteps() {
        if (!s.p.getBoolean("stepsOn", true)) return
        if (Build.VERSION.SDK_INT < 29 ||
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED)
            ContextCompat.startForegroundService(this, Intent(this, StepService::class.java))
    }

    private fun setupSettings() {
        fillSettings()
        b.remindersOn.setOnCheckedChangeListener { _, on ->
            s.p.edit().putBoolean("remindersOn", on).apply()
            Reminder.schedule(this)
        }
        b.stepsOn.setOnCheckedChangeListener { _, on ->
            s.p.edit().putBoolean("stepsOn", on).apply()
            if (on) startSteps() else {
                stopService(Intent(this, StepService::class.java))
                s.p.edit().remove("sensor").apply()
            }
        }
        b.resetToday.setOnClickListener {
            confirm("Delete today's water and steps?") {
                s.p.edit().remove("w_" + s.day(0)).remove("s_" + s.day(0)).putInt("last", 0).apply()
                refresh()
            }
        }
        b.resetAll.setOnClickListener {
            confirm("Delete ALL data and start over? This cannot be undone.") {
                s.times = s.times.map { it.substringBefore("|") + "|0" }
                Reminder.schedule(this)
                s.p.edit().clear().apply()
                fillSettings()
                showTimes()
                Reminder.schedule(this)
                startSteps()
                refresh()
            }
        }
    }

    private fun fillSettings() {
        b.name.setText(s.p.getString("name", ""))
        b.weight.setText(s.weight.toString())
        b.stepGoal.setText(s.stepGoal.toString())
        b.waterGoal.setText(s.p.getInt("goal", 0).takeIf { it > 0 }?.toString() ?: "")
        b.remindersOn.isChecked = s.p.getBoolean("remindersOn", true)
        b.stepsOn.isChecked = s.p.getBoolean("stepsOn", true)
    }

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("Yes") { _, _ -> action() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun refresh() {
        b.hello.text = "Hello, " + s.p.getString("name", "").orEmpty().ifEmpty { "Friend" }
        b.streak.text = "\uD83D\uDD25 ${s.streak()} day streak"
        b.ring.set(s.water(), s.goal)
        b.steps.text = "\uD83D\uDC63 ${s.steps()} of ${s.stepGoal} steps today"
        b.stats.text = s.summary()
        b.chart.invalidate()
        b.stepChart.invalidate()
        b.ring.bottle = s.p.getBoolean("bottle", false)
    }

    private fun customAmount() {
        val input = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; hint = "ml" }
        AlertDialog.Builder(this).setTitle("Add water (ml)").setView(input)
            .setPositiveButton("Add") { _, _ -> input.text.toString().toIntOrNull()?.takeIf { it in 1..2000 }?.let { s.add(it) } }
            .setNegativeButton("Cancel", null).show()
    }

    private fun showTimes() {
        b.times.removeAllViews()
        s.times.forEach { item ->
            val (t, on) = item.split("|")
            val row = LinearLayout(this)
            row.addView(SwitchCompat(this).apply {
                text = t; textSize = 24f; setPadding(0, 28, 32, 28); isChecked = on == "1"
                setOnCheckedChangeListener { _, checked ->
                    s.times = s.times.map { if (it.startsWith(t)) "$t|${if (checked) 1 else 0}" else it }
                    Reminder.schedule(this@MainActivity)
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Button(this).apply {
                text = "Delete"
                setOnClickListener { deleteTime(t) }
            })
            b.times.addView(row)
        }
    }

    private fun deleteTime(t: String) {
        // switch it off first so that its alarm is cancelled, then remove it
        s.times = s.times.map { if (it.startsWith(t)) "$t|0" else it }
        Reminder.schedule(this)
        s.times = s.times.filterNot { it.startsWith(t) }
        showTimes()
    }

    private fun sharePdf() {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = page.canvas
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; isFakeBoldText = true }
        c.drawText("Maji Mwilini Mbeya - Weekly Report (${s.day(0)})", 40f, 60f, p)
        p.textSize = 14f; p.isFakeBoldText = false
        s.summary().lines().forEachIndexed { i, line -> c.drawText(line, 40f, 100f + i * 24, p) }
        c.translate(40f, 270f)
        drawChart(c, 515f, 320f, s.thisWeek(), s.lastWeek(), s.goal)
        doc.finishPage(page)
        val file = File(cacheDir, "weekly_report.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Share report"))
    }
}
