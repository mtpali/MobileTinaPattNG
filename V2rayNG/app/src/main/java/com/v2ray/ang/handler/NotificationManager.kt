package com.v2ray.ang.handler

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.delay
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.helper.NotificationHelper
import com.v2ray.ang.ui.mobile.main.MainActivity
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.min

object NotificationManager {
    private const val NOTIFICATION_ID = 1
    private const val NOTIFICATION_PENDING_INTENT_CONTENT = 0
    private const val NOTIFICATION_PENDING_INTENT_STOP_V2RAY = 1
    private const val NOTIFICATION_ICON_THRESHOLD = 3000
    private const val QUERY_INTERVAL_MS = 3000L

    private var lastQueryTime = 0L
    private var mBuilder: NotificationCompat.Builder? = null
    private var speedNotificationJob: Job? = null
    private var mNotificationManager: NotificationManager? = null
    private var statusLine: String? = null
    private var lastContentText: String? = null
    private var notificationTitle = ""
    private var stopPendingIntent: PendingIntent? = null

    /**
     * Shows a line above the traffic text while the running profile cannot carry traffic yet;
     * pass null once it can. The Aether warm-up uses it, since Xray is up before the tunnel
     * behind it is.
     */
    @Synchronized
    fun setStatusLine(text: String?) {
        statusLine = text
        val builder = mBuilder ?: return
        val content = composeContentText()
        updateNotificationText(builder, content)
        getNotificationManager()?.notify(NOTIFICATION_ID, builder.build())
    }

    private fun updateNotificationText(builder: NotificationCompat.Builder, content: String?) {
        val packageName = getService()?.packageName ?: return
        val view = notificationView(packageName, R.layout.notification_vpn_expanded).apply {
            setTextViewText(R.id.notification_traffic, content.orEmpty())
        }
        builder.setContentText(content)
        builder.setCustomBigContentView(view)
    }

    private fun notificationView(packageName: String, layout: Int) = RemoteViews(packageName, layout).apply {
        setTextViewText(R.id.notification_profile, notificationTitle)
        // SystemUI supplies the font scale to Android 10+ RemoteViews, so keep these rows sized in dp.
        setTextViewTextSize(R.id.notification_profile, TypedValue.COMPLEX_UNIT_DIP, 12f)
        setTextViewTextSize(R.id.notification_stop_label, TypedValue.COMPLEX_UNIT_DIP, 12f)
        if (layout == R.layout.notification_vpn_expanded) {
            setTextViewTextSize(R.id.notification_traffic, TypedValue.COMPLEX_UNIT_DIP, 10f)
        }
        setOnClickPendingIntent(R.id.notification_stop, stopPendingIntent)
    }

    private fun composeContentText(): String? =
        listOfNotNull(statusLine, lastContentText?.takeIf { it.isNotEmpty() })
            .joinToString("\n")
            .ifEmpty { null }

    /**
     * Starts the speed notification.
     * @param currentConfig The current profile configuration.
     */
    fun startSpeedNotification() {
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_SPEED_ENABLED) != true) return
        if (speedNotificationJob != null || CoreServiceManager.isRunning() == false) return

        var lastZeroSpeed = false

        speedNotificationJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                lastZeroSpeed = updateSpeedNotificationOnce(lastZeroSpeed)
                delay(QUERY_INTERVAL_MS)
            }
        }
    }

    /**
     * Shows the notification.
     * @param currentConfig The current profile configuration.
     */
    @Synchronized
    fun showNotification(currentConfig: ProfileItem?) {
        val service = getService() ?: return

        // Reset last query time to avoid querying stats too soon after showing the notification
        lastQueryTime = System.currentTimeMillis()
        lastContentText = null

        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        val startMainIntent = Intent(service, MainActivity::class.java)
        val contentPendingIntent = PendingIntent.getActivity(service, NOTIFICATION_PENDING_INTENT_CONTENT, startMainIntent, flags)

        val stopV2RayIntent = Intent(AppConfig.BROADCAST_ACTION_SERVICE)
        stopV2RayIntent.`package` = AppConfig.ANG_PACKAGE
        stopV2RayIntent.putExtra("key", AppConfig.MSG_STATE_STOP)
        stopPendingIntent = PendingIntent.getBroadcast(service, NOTIFICATION_PENDING_INTENT_STOP_V2RAY, stopV2RayIntent, flags)

        notificationTitle = currentConfig?.remarks ?: service.getString(R.string.app_name)
        val channelId = createNotificationChannel()

        val builder = NotificationCompat.Builder(service, channelId)
            .setSmallIcon(R.drawable.ic_stat_name)
            .setContentTitle(notificationTitle)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(notificationView(service.packageName, R.layout.notification_vpn_compact))
        updateNotificationText(builder, composeContentText())
        mBuilder = builder

        service.startForeground(NOTIFICATION_ID, builder.build())
    }

    /**
     * Fulfills or refreshes the foreground-service contract before a start command can
     * return early. A duplicate startForegroundService call still requires the service
     * to enter foreground state promptly, even when the core is already running.
     */
    @Synchronized
    fun ensureForeground() {
        val service = getService() ?: return
        val notification = mBuilder?.build()
        if (notification == null) showNotification(null) else service.startForeground(NOTIFICATION_ID, notification)
    }

    /**
     * Cancels the notification. Leaving the foreground removes the notification a service holds
     * there, but the proxy-only and the root service tear down in onDestroy, when stopSelf() has
     * already taken them out of the foreground: whatever was posted since is an ordinary
     * notification, and it is cancelled by its id.
     */
    @Synchronized
    fun cancelNotification() {
        val service = getService() ?: return
        speedNotificationJob?.cancel()
        speedNotificationJob = null
        service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
        getNotificationManager()?.cancel(NOTIFICATION_ID)

        mBuilder = null
        stopPendingIntent = null
        statusLine = null
        lastContentText = null
        mNotificationManager = null
    }

    /**
     * Stops the speed notification.
     */
    fun stopSpeedNotification() {
        speedNotificationJob?.let {
            it.cancel()
            speedNotificationJob = null
            updateNotification("", 0, 0)
        }
    }

    /**
     * Creates the notification channel.
     * @return The channel ID.
     */
    private fun createNotificationChannel(): String {
        val channelId = AppConfig.RAY_NG_CHANNEL_ID
        val service = getService() ?: return channelId
        NotificationHelper.ensureNotificationChannel(
            context = service,
            channelId = channelId,
            channelNameRes = R.string.notification_channel_service,
            // Foreground-service notifications must remain visible; LOW is silent but valid.
            importance = NotificationManager.IMPORTANCE_LOW,
        ) {
            lightColor = Color.DKGRAY
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        return channelId
    }

    /**
     * Updates the notification with the given content text and traffic data.
     * @param contentText The content text.
     * @param proxyTraffic The proxy traffic.
     * @param directTraffic The direct traffic.
     */
    @Synchronized
    private fun updateNotification(contentText: String?, proxyTraffic: Long, directTraffic: Long) {
        // Taken once: the speed job runs on its own thread, and a stop clears the builder meanwhile.
        val builder = mBuilder ?: return
        if (proxyTraffic < NOTIFICATION_ICON_THRESHOLD && directTraffic < NOTIFICATION_ICON_THRESHOLD) {
            builder.setSmallIcon(R.drawable.ic_stat_name)
        } else if (proxyTraffic > directTraffic) {
            builder.setSmallIcon(R.drawable.ic_stat_proxy)
        } else {
            builder.setSmallIcon(R.drawable.ic_stat_direct)
        }
        lastContentText = contentText
        val content = composeContentText()
        updateNotificationText(builder, content)
        getNotificationManager()?.notify(NOTIFICATION_ID, builder.build())
    }

    /**
     * Gets the notification manager.
     * @return The notification manager.
     */
    private fun getNotificationManager(): NotificationManager? {
        if (mNotificationManager == null) {
            val service = getService() ?: return null
            mNotificationManager = service.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        }
        return mNotificationManager
    }

    /**
     * Appends the speed string to the given text.
     * @param text The text to append to.
     * @param name The name of the tag.
     * @param up The uplink speed.
     * @param down The downlink speed.
     */
    private fun appendSpeedString(text: StringBuilder, name: String?, up: Double, down: Double) {
        var n = name ?: "no tag"
        n = n.take(min(n.length, 6))
        text.append(n)
        for (i in n.length..6 step 2) {
            text.append("\t")
        }
        text.append("•  ${up.toLong().toSpeedString()}↑  ${down.toLong().toSpeedString()}↓\n")
    }

    /**
     * Updates the speed notification once.
     * Queries traffic stats, separates proxy and direct, and updates the notification.
     * @param lastZeroSpeed The previous zero speed state.
     * @return The current zero speed state.
     */
    private fun updateSpeedNotificationOnce(lastZeroSpeed: Boolean): Boolean {
        val queryTime = System.currentTimeMillis()
        val sinceLastQueryIn = (queryTime - lastQueryTime)

        // If the query interval is too short, skip this round to avoid excessive CPU usage
        if (sinceLastQueryIn < QUERY_INTERVAL_MS) {
            LogUtil.w(AppConfig.TAG, "Query interval too short: ${sinceLastQueryIn}ms, skipping")
            lastQueryTime = queryTime
            return lastZeroSpeed
        }
        val sinceLastQueryInSeconds = sinceLastQueryIn / 1000.0

        var proxyUplink = 0L
        var proxyDownlink = 0L
        var directUplink = 0L
        var directDownlink = 0L

        CoreServiceManager.queryAllOutboundTrafficStats().forEach { stat ->
            when {
                // PattNG: the Aether core's tunnel, the traffic of the outbound that dials it a second time.
                stat.tag == AppConfig.TAG_EXIT_NODE -> Unit

                stat.tag == AppConfig.TAG_DIRECT -> {
                    when (stat.direction) {
                        AppConfig.UPLINK -> directUplink += stat.value
                        AppConfig.DOWNLINK -> directDownlink += stat.value
                    }
                }

                // Accumulate stats for all proxy outbounds (including custom subscription tags)
                stat.tag != AppConfig.TAG_BLOCKED -> {
                    when (stat.direction) {
                        AppConfig.UPLINK -> proxyUplink += stat.value
                        AppConfig.DOWNLINK -> proxyDownlink += stat.value
                    }
                }
            }
        }

        val proxyTotal = proxyUplink + proxyDownlink
        val directTotal = directUplink + directDownlink
        val zeroSpeed = proxyTotal + directTotal == 0L
        if (!zeroSpeed || !lastZeroSpeed) {
            val text = StringBuilder()
            appendSpeedString(
                text, AppConfig.TAG_PROXY,
                proxyUplink / sinceLastQueryInSeconds,
                proxyDownlink / sinceLastQueryInSeconds
            )

            appendSpeedString(
                text, AppConfig.TAG_DIRECT,
                directUplink / sinceLastQueryInSeconds,
                directDownlink / sinceLastQueryInSeconds
            )
            updateNotification(text.toString(), proxyTotal, directTotal)
        }
        lastQueryTime = queryTime
        return zeroSpeed
    }

    /**
     * Gets the service instance.
     * @return The service instance.
     */
    private fun getService(): Service? {
        return CoreServiceManager.serviceControl?.get()?.getService()
    }
}
