package com.v2ray.ang.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.core.MobileTinaSessionLimiter

/** Stops the active core after one continuous 24-hour session. */
class MobileTinaSessionLimitReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != MobileTinaSessionLimiter.ACTION_SESSION_LIMIT) return
        LauncherManager.stopService(context.applicationContext)
    }
}
