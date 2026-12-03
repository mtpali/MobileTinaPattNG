package com.v2ray.ang.handler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.v2ray.ang.AppConfig
import com.v2ray.ang.receiver.MobileTinaExpiryReceiver
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import javax.net.ssl.HttpsURLConnection
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Schedules expiry markers using internet time rather than the phone wall clock.
 *
 * The HTTPS Date header is sampled before an alarm is scheduled. The resulting delay is
 * then measured with Android's monotonic elapsed-realtime clock, so manually changing the
 * device date or time cannot move an already scheduled expiry. After a reboot (or when the
 * alarm fires), internet time is sampled again before the subscription is retired.
 */
internal object MobileTinaExpiryManager {
    const val ACTION_EXPIRE = "${AppConfig.ANG_PACKAGE}.action.CONFIG_EXPIRE"
    const val EXTRA_SUBSCRIPTION_ID = "mobiletina_expiry_subscription_id"

    private const val PREFS_NAME = "mobiletina_config_expiry"
    private const val KEY_TRIGGER_PREFIX = "trigger_at_millis_"
    private const val LEGACY_KEY_TRIGGER = "trigger_at_millis"
    private const val KEY_PENDING_SUBSCRIPTIONS = "MOBILETINA_EXPIRY_PENDING_SUBSCRIPTIONS"
    private const val WORK_INPUT_SUBSCRIPTION_ID = "subscription_id"
    private const val VERIFY_WORK_PREFIX = "mobiletina_expiry_verify_"
    private const val FALLBACK_WORK_PREFIX = "mobiletina_expiry_fallback_"
    private const val MIN_VALID_NETWORK_TIME = 1_704_067_200_000L // 2024-01-01 UTC
    private const val MAX_VALID_NETWORK_TIME = 4_102_444_800_000L // 2100-01-01 UTC

    private val NETWORK_TIME_SOURCES = arrayOf(
        "https://api.github.com/zen",
        "https://www.gstatic.com/generate_204",
        "https://www.cloudflare.com/cdn-cgi/trace"
    )

    fun sync(context: Context, subscriptionId: String, expiry: CustomSubscriptionExpiry) {
        val trigger = expiry.epochSeconds?.takeIf { it in 1L..(Long.MAX_VALUE / 1_000L) }?.times(1_000L)
        if (trigger == null) {
            cancelForSubscription(context, subscriptionId)
        } else {
            persistAndVerify(context.applicationContext, subscriptionId, trigger)
        }
    }

    fun scheduleImportedMarker(context: Context, generation: Long): Boolean {
        if (!MmkvManager.requestImportedExpiry(generation)) return false
        enqueueVerification(context.applicationContext, AppConfig.DEFAULT_SUBSCRIPTION_ID, ExistingWorkPolicy.REPLACE)
        return true
    }

    fun checkRemoteMarker(context: Context, subscriptionId: String) {
        if (MmkvManager.hasRetirementMarker(subscriptionId)) {
            enqueueVerification(context.applicationContext, subscriptionId, ExistingWorkPolicy.KEEP)
        }
    }

    fun recoverPending(context: Context) {
        val app = context.applicationContext
        migrateLegacyEntry(app)
        val restoredProfile = runCatching { MmkvManager.restoreImportedExpiryProfile() }.onFailure { error ->
            LogUtil.w(AppConfig.TAG, "Unable to restore the saved expiry profile", error)
        }.getOrDefault(false)
        if (restoredProfile) MessageHelper.sendMsg2UI(app, AppConfig.MSG_SERVERS_CHANGED, "")
        val groups = MmkvManager.decodeSubsList() + AppConfig.DEFAULT_SUBSCRIPTION_ID
        val importedMarker = AppConfig.DEFAULT_SUBSCRIPTION_ID.takeIf { MmkvManager.hasPendingImportedExpiry() }
        (pendingSubscriptionIds() + groups.filter(MmkvManager::hasRetirementMarker) + listOfNotNull(importedMarker))
            .distinct()
            .forEach { enqueueVerification(app, it, ExistingWorkPolicy.KEEP) }
    }

    fun cancel(context: Context, activeVerifier: String? = null) {
        val app = context.applicationContext
        val subscriptionIds = pendingSubscriptionIds()
        subscriptionIds.forEach { subscriptionId ->
            MmkvManager.encodeSettings(triggerKey(subscriptionId), 0L)
        }
        MmkvManager.encodeSettings(KEY_PENDING_SUBSCRIPTIONS, mutableSetOf<String>())
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        subscriptionIds.forEach { subscriptionId ->
            if (subscriptionId == activeVerifier) cancelAlarmAndFallback(app, subscriptionId)
            else cancelScheduled(app, subscriptionId)
        }
    }

    fun cancelForSubscription(context: Context, subscriptionId: String) {
        if (subscriptionId.isBlank()) return
        val app = context.applicationContext
        val hadPendingTrigger = readTrigger(subscriptionId) > 0L
        removePendingTrigger(subscriptionId)
        if (hadPendingTrigger) cancelScheduled(app, subscriptionId)
    }

    fun requestOnlineVerification(context: Context, subscriptionId: String) {
        if (subscriptionId.isBlank()) return
        enqueueVerification(context.applicationContext, subscriptionId, ExistingWorkPolicy.REPLACE)
    }

    @Synchronized
    private fun persistAndVerify(context: Context, subscriptionId: String, trigger: Long) {
        val pending = pendingSubscriptionIds().toMutableSet()
        pending.add(subscriptionId)
        MmkvManager.encodeSettings(triggerKey(subscriptionId), trigger)
        MmkvManager.encodeSettings(KEY_PENDING_SUBSCRIPTIONS, pending)
        enqueueVerification(context, subscriptionId, ExistingWorkPolicy.REPLACE)
    }

    private suspend fun verifyWithNetworkTime(context: Context, subscriptionId: String): Boolean {
        if (MmkvManager.dataResetInProgress()) return false
        val trigger = readTrigger(subscriptionId)
        val marker = MmkvManager.hasRetirementMarker(subscriptionId)
        if (subscriptionId == AppConfig.DEFAULT_SUBSCRIPTION_ID && MmkvManager.hasPendingImportedExpiry()) {
            if (MmkvManager.shouldFinishImportedExpiry()) {
                return MobileTinaResetManager.resetForImportedExpiry(context)
            }
            MmkvManager.clearMissingImportedExpiryMarker()
        }
        if (trigger <= 0L && !marker) return true
        if (!subscriptionStillExists(subscriptionId)) {
            cancelAlarmAndFallback(context, subscriptionId)
            removePendingTrigger(subscriptionId)
            return true
        }
        if (!marker) {
            val networkNow = fetchNetworkEpochMillis() ?: return false
            if (readTrigger(subscriptionId) != trigger) return true
            if (MmkvManager.dataResetInProgress()) return false
            if (networkNow < trigger) {
                scheduleFromTrustedDelay(context, subscriptionId, trigger - networkNow)
                return true
            }
        }
        return MobileTinaResetManager.withStoppedTunnel(context) { lease ->
            val stillDue = if (marker) {
                MmkvManager.hasRetirementMarker(subscriptionId)
            } else {
                readTrigger(subscriptionId) == trigger
            }
            if (!stillDue || !subscriptionStillExists(subscriptionId)) return@withStoppedTunnel true
            if (!MmkvManager.retireSubscription(lease, subscriptionId, marker)) return@withStoppedTunnel false
            removePendingTrigger(subscriptionId)
            SubscriptionUpdater.cancelOne(context, subscriptionId)
            cancelAlarmAndFallback(context, subscriptionId)
            MessageHelper.sendMsg2UI(context, AppConfig.MSG_SERVERS_CHANGED, "")
            true
        }
    }

    private fun subscriptionStillExists(subscriptionId: String): Boolean {
        return if (subscriptionId == AppConfig.DEFAULT_SUBSCRIPTION_ID) {
            MmkvManager.decodeServerList(subscriptionId).isNotEmpty()
        } else {
            MmkvManager.decodeSubscription(subscriptionId) != null
        }
    }

    private fun scheduleFromTrustedDelay(context: Context, subscriptionId: String, delayMillis: Long) {
        val delay = delayMillis.coerceAtLeast(1L)
        cancelAlarmAndFallback(context, subscriptionId)

        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = expiryPendingIntent(context, subscriptionId)
        val elapsedTrigger = SystemClock.elapsedRealtime() + delay
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, elapsedTrigger, pendingIntent)
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, elapsedTrigger, pendingIntent)
            }
        } catch (_: SecurityException) {
            alarm.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, elapsedTrigger, pendingIntent)
        }

        val fallback = verificationRequest(subscriptionId, delay)
        WorkManager.getInstance(context).enqueueUniqueWork(
            fallbackWorkName(subscriptionId),
            ExistingWorkPolicy.REPLACE,
            fallback
        )
    }

    private fun enqueueVerification(
        context: Context,
        subscriptionId: String,
        policy: ExistingWorkPolicy
    ) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            verifyWorkName(subscriptionId),
            policy,
            verificationRequest(subscriptionId, 0L)
        )
    }

    private fun verificationRequest(subscriptionId: String, delayMillis: Long): androidx.work.OneTimeWorkRequest {
        val importedMarker = subscriptionId == AppConfig.DEFAULT_SUBSCRIPTION_ID && MmkvManager.hasPendingImportedExpiry()
        val builder = OneTimeWorkRequestBuilder<ExpiryVerificationWorker>()
            .setInputData(workDataOf(WORK_INPUT_SUBSCRIPTION_ID to subscriptionId))
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
        if (!importedMarker) {
            builder.setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        }
        // On Android 12+ this maps to an expedited JobScheduler job. Older Android
        // versions would require a foreground notification for expedited WorkManager
        // jobs, so they retain the ordinary zero-delay path.
        if (delayMillis == 0L && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
        return builder.build()
    }

    private fun cancelScheduled(context: Context, subscriptionId: String) {
        cancelAlarmAndFallback(context, subscriptionId)
        WorkManager.getInstance(context).cancelUniqueWork(verifyWorkName(subscriptionId))
    }

    private fun cancelAlarmAndFallback(context: Context, subscriptionId: String) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .cancel(expiryPendingIntent(context, subscriptionId))
        WorkManager.getInstance(context).cancelUniqueWork(fallbackWorkName(subscriptionId))
    }

    private fun expiryPendingIntent(context: Context, subscriptionId: String): PendingIntent {
        val intent = Intent(context, MobileTinaExpiryReceiver::class.java)
            .setAction(ACTION_EXPIRE)
            .setData(Uri.parse("mobiletina://config-expiry/${Uri.encode(subscriptionId)}"))
            .putExtra(EXTRA_SUBSCRIPTION_ID, subscriptionId)
        return PendingIntent.getBroadcast(
            context,
            requestCode(subscriptionId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun pendingSubscriptionIds(): List<String> =
        MmkvManager.decodeSettingsStringSet(KEY_PENDING_SUBSCRIPTIONS)
            .orEmpty()
            .filter { subscriptionId ->
                subscriptionId.isNotBlank() && readTrigger(subscriptionId) > 0L
            }

    private fun migrateLegacyEntry(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val legacyTrigger = prefs.getLong(LEGACY_KEY_TRIGGER, 0L)
        if (legacyTrigger <= 0L) return

        val target = MmkvManager.decodeSettingsString(AppConfig.CACHE_SUBSCRIPTION_ID).orEmpty()
        val editor = prefs.edit().remove(LEGACY_KEY_TRIGGER)
        if (target.isNotBlank() && readTrigger(target) <= 0L && subscriptionStillExists(target)) {
            val pending = pendingSubscriptionIds().toMutableSet()
            pending.add(target)
            MmkvManager.encodeSettings(triggerKey(target), legacyTrigger)
            MmkvManager.encodeSettings(KEY_PENDING_SUBSCRIPTIONS, pending)
        }
        editor.commit()
    }

    private fun readTrigger(subscriptionId: String): Long =
        MmkvManager.decodeSettingsLong(triggerKey(subscriptionId), 0L)

    @Synchronized
    private fun removePendingTrigger(subscriptionId: String) {
        MmkvManager.encodeSettings(triggerKey(subscriptionId), 0L)
        val pending = MmkvManager.decodeSettingsStringSet(KEY_PENDING_SUBSCRIPTIONS).orEmpty().toMutableSet()
        if (pending.remove(subscriptionId)) {
            MmkvManager.encodeSettings(KEY_PENDING_SUBSCRIPTIONS, pending)
        }
    }

    private fun triggerKey(subscriptionId: String) = KEY_TRIGGER_PREFIX + subscriptionId

    private fun verifyWorkName(subscriptionId: String) = VERIFY_WORK_PREFIX + stableToken(subscriptionId)

    private fun fallbackWorkName(subscriptionId: String) = FALLBACK_WORK_PREFIX + stableToken(subscriptionId)

    private fun stableToken(subscriptionId: String): String = MessageDigest.getInstance("SHA-256")
        .digest(subscriptionId.toByteArray(StandardCharsets.UTF_8))
        .take(12)
        .joinToString("") { "%02x".format(it) }

    private fun requestCode(subscriptionId: String): Int = subscriptionId.hashCode() and Int.MAX_VALUE

    private suspend fun fetchNetworkEpochMillis(): Long? = withContext(Dispatchers.IO) {
        NETWORK_TIME_SOURCES.firstNotNullOfOrNull { source ->
            fetchNetworkEpochMillis(source)
        }
    }

    private fun fetchNetworkEpochMillis(source: String): Long? {
        val separator = if ('?' in source) '&' else '?'
        val url = URI("$source${separator}mobiletina_clock=${SystemClock.elapsedRealtime()}").toURL()
        val connection = (url.openConnection() as HttpsURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 7_000
            useCaches = false
            instanceFollowRedirects = false
            setRequestProperty("Cache-Control", "no-cache, no-store")
            setRequestProperty("Pragma", "no-cache")
            setRequestProperty("User-Agent", "MobileTina-Android")
            setRequestProperty("Connection", "close")
        }

        val startedAt = SystemClock.elapsedRealtime()
        return try {
            val responseCode = connection.responseCode
            val completedAt = SystemClock.elapsedRealtime()
            val serverEpoch = connection.getHeaderFieldDate("Date", -1L)
            if (responseCode !in 200..299 || serverEpoch !in MIN_VALID_NETWORK_TIME..MAX_VALID_NETWORK_TIME) {
                null
            } else {
                LogUtil.i(AppConfig.TAG, "Internet time verified with ${url.host}")
                serverEpoch + ((completedAt - startedAt).coerceAtLeast(0L) / 2L)
            }
        } catch (e: Exception) {
            LogUtil.w(AppConfig.TAG, "Internet time source failed: ${url.host}", e)
            null
        } finally {
            connection.disconnect()
        }
    }

    class ExpiryVerificationWorker(appContext: Context, params: WorkerParameters) :
        CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result {
            val subscriptionId = inputData.getString(WORK_INPUT_SUBSCRIPTION_ID).orEmpty()
            if (subscriptionId.isBlank()) return Result.failure()
            return if (verifyWithNetworkTime(applicationContext, subscriptionId)) {
                Result.success()
            } else {
                Result.retry()
            }
        }
    }
}
