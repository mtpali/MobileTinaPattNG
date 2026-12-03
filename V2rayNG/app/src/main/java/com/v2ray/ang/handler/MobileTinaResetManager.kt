package com.v2ray.ang.handler

import android.app.ActivityManager
import android.content.Context
import android.os.SystemClock
import com.v2ray.ang.AppConfig
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.core.MobileTinaSessionLimiter
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.service.CoreProxyOnlyService
import com.v2ray.ang.service.CoreRootService
import com.v2ray.ang.service.CoreVpnService
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Stops a live tunnel before erasing the VPN profiles and subscriptions. */
internal object MobileTinaResetManager {
    suspend fun reset(context: Context): Boolean = withStoppedTunnel(context) { lease ->
        clearVpnData(context.applicationContext, lease)
    }

    suspend fun resetForImportedExpiry(context: Context): Boolean = withStoppedTunnel(context) { lease ->
        if (!MmkvManager.shouldFinishImportedExpiry()) return@withStoppedTunnel true
        val app = context.applicationContext
        if (clearVpnData(app, lease, expiredByImport = true)) {
            MessageHelper.sendMsg2UI(app, AppConfig.MSG_SERVERS_CHANGED, "")
        }
        true
    }

    private fun clearVpnData(context: Context, lease: Long, expiredByImport: Boolean = false): Boolean {
        MobileTinaSessionLimiter.cancel(context)
        val activeVerifier = AppConfig.DEFAULT_SUBSCRIPTION_ID.takeIf { expiredByImport }
        MobileTinaExpiryManager.cancel(context, activeVerifier)
        MmkvManager.decodeSubsList().forEach { SubscriptionUpdater.cancelOne(context, it) }
        return MmkvManager.clearProfilesAndSubscriptions(lease, expiredByImport)
    }

    internal suspend fun withStoppedTunnel(context: Context, operation: (lease: Long) -> Boolean): Boolean =
        withContext(NonCancellable + Dispatchers.IO) {
            val app = context.applicationContext
            var lease: Long? = null
            try {
                lease = MmkvManager.beginDataReset() ?: return@withContext false
                if (!stopAndAwait(app)) return@withContext false
                operation(lease)
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "VPN profile cleanup failed", error)
                false
            } finally {
                lease?.let(MmkvManager::endDataReset)
            }
        }

    private suspend fun stopAndAwait(context: Context): Boolean {
        val request = maxOf(
            SystemClock.elapsedRealtimeNanos(),
            MmkvManager.decodeSettingsLong(AppConfig.CACHE_SERVICE_STOP_REQUEST, 0L),
            MmkvManager.decodeSettingsLong(AppConfig.CACHE_SERVICE_STOP_COMPLETED, 0L),
        ) + 1
        MmkvManager.encodeSettings(AppConfig.CACHE_SERVICE_STOP_REQUEST, request)
        LauncherManager.stopService(context)
        val evidence = ResetStopEvidence()
        val start = SystemClock.elapsedRealtime()
        val retryAt = ArrayDeque(listOf(300L, 900L, 1_800L))
        while (SystemClock.elapsedRealtime() - start < 15_000L) {
            val acknowledged = !MmkvManager.decodeSettingsBool(AppConfig.CACHE_SERVICE_RUNNING) &&
                MmkvManager.decodeSettingsLong(AppConfig.CACHE_SERVICE_STOP_COMPLETED, 0L) == request
            if (acknowledged || evidence.record(ownCoreServicePresent(context))) {
                MmkvManager.encodeSettings(AppConfig.CACHE_SERVICE_RUNNING, false)
                return true
            }
            val nextRetry = retryAt.firstOrNull()
            if (nextRetry != null && SystemClock.elapsedRealtime() - start >= nextRetry) {
                retryAt.removeFirst()
                LauncherManager.stopService(context)
            }
            delay(100L)
        }
        return false
    }

    // Android O+ still exposes this app's own services. Use it when a daemon cannot reply,
    // such as after a process kill; remove this fallback when there is a public own-service snapshot API.
    @Suppress("DEPRECATION")
    private fun ownCoreServicePresent(context: Context): Boolean? {
        val manager = context.getSystemService(ActivityManager::class.java) ?: return null
        return runCatching {
            manager.getRunningServices(Int.MAX_VALUE).any {
                it.service.packageName == context.packageName && it.service.className in coreServiceNames
            }
        }.onFailure { error ->
            LogUtil.w(AppConfig.TAG, "Could not read the app's VPN, proxy and root service state during reset", error)
        }.getOrNull()
    }

    private val coreServiceNames = setOf(
        CoreVpnService::class.java.name, CoreProxyOnlyService::class.java.name, CoreRootService::class.java.name,
    )
}

internal class ResetStopEvidence {
    private var consecutiveAbsent = 0

    fun record(servicePresent: Boolean?): Boolean {
        consecutiveAbsent = if (servicePresent == false) consecutiveAbsent + 1 else 0
        return consecutiveAbsent >= 3
    }
}
