package com.v2ray.ang.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.v2ray.ang.AppConfig
import com.v2ray.ang.receiver.MobileTinaSessionLimitReceiver

object MobileTinaSessionLimiter {
    const val ACTION_SESSION_LIMIT = "${AppConfig.ANG_PACKAGE}.action.VPN_SESSION_LIMIT"

    private const val REQUEST_CODE = 24001

    fun schedule(context: Context) {
        val app = context.applicationContext
        val alarm = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = sessionLimitPendingIntent(app)
        val triggerAt = SessionLimitPolicy.triggerAt(SystemClock.elapsedRealtime())

        alarm.cancel(pendingIntent)
        val canScheduleExact = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarm.canScheduleExactAlarms()
        try {
            if (SessionLimitPolicy.useExactAlarm(Build.VERSION.SDK_INT, canScheduleExact)) {
                alarm.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                alarm.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarm.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAt,
                pendingIntent
            )
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        val alarm = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(sessionLimitPendingIntent(app))
    }

    private fun sessionLimitPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MobileTinaSessionLimitReceiver::class.java)
            .setAction(ACTION_SESSION_LIMIT)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

internal object SessionLimitPolicy {
    const val MAX_SESSION_MILLIS = 24L * 60L * 60L * 1000L

    fun triggerAt(elapsedRealtimeMillis: Long): Long = elapsedRealtimeMillis + MAX_SESSION_MILLIS

    fun useExactAlarm(sdkInt: Int, canScheduleExactAlarms: Boolean): Boolean =
        sdkInt < Build.VERSION_CODES.S || canScheduleExactAlarms
}
