package com.example.maji

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

class Reminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) {
            schedule(c)
            if (Build.VERSION.SDK_INT < 29 || ContextCompat.checkSelfPermission(c,
                    Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED)
                if (Store(c).p.getBoolean("stepsOn", true)) ContextCompat.startForegroundService(c, Intent(c, StepService::class.java))
            return
        }
        val s = Store(c)
        if (s.water() >= s.goal) return
        val nm = c.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel("water", "Water reminders", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        nm.notify(2, NotificationCompat.Builder(c, "water").setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Time to drink water").setContentText("${s.goal - s.water()} ml remaining today")
            .setContentIntent(open).setAutoCancel(true).build())
    }

    companion object {
        fun schedule(c: Context) {
            val am = c.getSystemService(AlarmManager::class.java)
            Store(c).times.forEach {
                val (t, on) = it.split("|")
                val (h, m) = t.split(":").map(String::toInt)
                val pi = PendingIntent.getBroadcast(c, h * 60 + m, Intent(c, Reminder::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                am.cancel(pi)
                if (on == "1" && Store(c).p.getBoolean("remindersOn", true)) {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0)
                        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DATE, 1)
                    }
                    am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
                }
            }
        }
    }
}
