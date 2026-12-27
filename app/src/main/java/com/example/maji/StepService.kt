package com.example.maji

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.*
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class StepService : Service(), SensorEventListener {
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel("steps", "Step counting", NotificationManager.IMPORTANCE_LOW))
        val note = NotificationCompat.Builder(this, "steps").setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Counting your steps").setOngoing(true).build()
        ServiceCompat.startForeground(this, 1, note,
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0)
        val sm = getSystemService(SensorManager::class.java)
        sm.unregisterListener(this)
        sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        return START_STICKY
    }

    // The sensor gives the total since reboot, so save only the difference
    override fun onSensorChanged(e: SensorEvent) {
        val s = Store(this)
        val total = e.values[0].toInt()
        val last = s.p.getInt("sensor", -1)
        val delta = if (last < 0) 0 else if (total >= last) total - last else total
        s.p.edit().putInt("sensor", total).putInt("s_" + s.day(0), s.steps() + delta).apply()
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    override fun onDestroy() {
        getSystemService(SensorManager::class.java).unregisterListener(this)
        super.onDestroy()
    }
}
