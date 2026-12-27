package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock

object WidgetSyncScheduler {
    const val ACTION_SYNC_WIDGETS = "com.example.action.SYNC_DASHBOARD_WIDGETS"
    const val SYNC_INTERVAL_MS = 10L * 60L * 1000L // 10 minutes
    private const val REQUEST_CODE = 7101

    fun schedule(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, WidgetSyncReceiver::class.java).apply {
            action = ACTION_SYNC_WIDGETS
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val firstTrigger = SystemClock.elapsedRealtime() + SYNC_INTERVAL_MS
        runCatching {
            alarmManager.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME,
                firstTrigger,
                SYNC_INTERVAL_MS,
                pi
            )
        }
    }
}
