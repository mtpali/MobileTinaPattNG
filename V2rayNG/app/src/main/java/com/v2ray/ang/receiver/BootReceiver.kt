package com.v2ray.ang.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.v2ray.ang.handler.MobileTinaExpiryManager
import java.util.concurrent.Executors

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (context.getSystemService(UserManager::class.java)?.isUserUnlocked != true) return
        val pending = goAsync()
        val app = context.applicationContext
        val executor = Executors.newSingleThreadExecutor()
        executor.execute {
            try {
                MobileTinaExpiryManager.recoverPending(app)
            } finally {
                executor.shutdown()
                pending.finish()
            }
        }
    }
}
