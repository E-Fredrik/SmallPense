package com.cukupsampaigajian.data.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object EmptyDayReminderScheduler {
    fun schedule(context: Context, intervalHours: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, EmptyDayReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            EmptyDayReminderReceiver.REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val intervalMs = intervalHours.coerceIn(1, 24) * 3_600_000L
        val triggerAt = System.currentTimeMillis() + intervalMs
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            intervalMs,
            pendingIntent
        )
    }
}
