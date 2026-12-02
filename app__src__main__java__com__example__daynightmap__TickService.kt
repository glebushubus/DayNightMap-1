package com.example.daynightmap

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.os.*

/** Раз в минуту (на минутной границе) обновляет виджет, пока экран включён. При выключенном экране спит. */
class TickService : Service() {
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { MapWidget.updateAll(this@TickService); schedule() }
    }
    private val rec = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == Intent.ACTION_SCREEN_OFF) h.removeCallbacks(tick)
            else { MapWidget.updateAll(c); schedule() }
        }
    }

    private fun schedule() {
        h.removeCallbacks(tick)
        h.postDelayed(tick, 60_000 - System.currentTimeMillis() % 60_000 + 50)
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("tick", "Обновление карты", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "tick")
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Карта дня и ночи")
            .setContentText("Виджет обновляется")
            .setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)

        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT); addAction(Intent.ACTION_TIME_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rec, f, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(rec, f)

        if (getSystemService(PowerManager::class.java).isInteractive) { MapWidget.updateAll(this); schedule() }
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int) = START_STICKY
    override fun onBind(i: Intent?): IBinder? = null
    override fun onDestroy() { h.removeCallbacks(tick); unregisterReceiver(rec); super.onDestroy() }

    companion object {
        fun start(c: Context) {
            try { c.startForegroundService(Intent(c, TickService::class.java)) } catch (_: Exception) {}
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        TickService.start(c)
        MapWidget.updateAll(c)
    }
}
