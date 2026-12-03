package com.v2ray.ang.receiver

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.service.SmartConnectServiceDelegate
import com.v2ray.ang.ui.WidgetPermissionActivity

class WidgetProvider : AppWidgetProvider() {
    private val serviceEvents = setOf(
        AppConfig.MSG_STATE_CONNECTING, AppConfig.MSG_STATE_RUNNING, AppConfig.MSG_STATE_NOT_RUNNING,
        AppConfig.MSG_STATE_START_SUCCESS, AppConfig.MSG_STATE_START_FAILURE, AppConfig.MSG_STATE_STOP_SUCCESS,
    )

    /**
     * This method is called every time the widget is updated.
     * It updates the widget background based on the V2Ray service running state.
     *
     * @param context The Context in which the receiver is running.
     * @param appWidgetManager The AppWidgetManager instance.
     * @param appWidgetIds The appWidgetIds for which an update is needed.
     */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        updateWidgetBackground(context, appWidgetManager, appWidgetIds, CoreServiceManager.isServiceRunning())
    }

    /**
     * Updates the widget background based on whether the V2Ray service is running.
     *
     * @param context The Context in which the receiver is running.
     * @param appWidgetManager The AppWidgetManager instance.
     * @param appWidgetIds The appWidgetIds for which an update is needed.
     * @param isRunning Boolean indicating if the V2Ray service is running.
     */
    private fun updateWidgetBackground(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray, isRunning: Boolean) {
        val remoteViews = RemoteViews(context.packageName, R.layout.widget_switch)
        val intent = Intent(context, WidgetProvider::class.java)
        intent.action = AppConfig.BROADCAST_ACTION_WIDGET_CLICK
        intent.setPackage(AppConfig.ANG_PACKAGE)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            R.id.layout_switch,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val appIcon = context.packageManager.getApplicationIcon(context.applicationInfo)
        remoteViews.setImageViewBitmap(R.id.image_switch, appIcon.toBitmap())
        remoteViews.setTextViewTextSize(R.id.widget_label, TypedValue.COMPLEX_UNIT_DIP, 11f)
        remoteViews.setOnClickPendingIntent(R.id.layout_switch, pendingIntent)
        val action = if (isRunning || SmartConnectServiceDelegate.isPendingInDaemon()) R.string.acc_stop else R.string.acc_start
        remoteViews.setContentDescription(R.id.layout_switch, context.getString(action))

        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(appWidgetId, remoteViews)
        }
    }

    /**
     * This method is called when the BroadcastReceiver is receiving an Intent broadcast.
     * It handles widget click actions and updates the widget background based on the V2Ray service state.
     *
     * @param context The Context in which the receiver is running.
     * @param intent The Intent being received.
     */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (AppConfig.BROADCAST_ACTION_WIDGET_CLICK == intent.action) {
            when {
                CoreServiceManager.isServiceRunning() || SmartConnectServiceDelegate.isPendingInDaemon() ->
                    LauncherManager.stopService(context)
                SettingsManager.isVpnMode() && VpnService.prepare(context) != null ->
                    context.startActivity(Intent(context, WidgetPermissionActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                else -> LauncherManager.startSmartService(context, toggle = true)
            }
        } else if (Intent.ACTION_MY_PACKAGE_REPLACED == intent.action ||
            (intent.action == AppConfig.BROADCAST_ACTION_ACTIVITY && intent.getIntExtra("key", 0) in serviceEvents)
        ) {
            val manager = AppWidgetManager.getInstance(context)
            onUpdate(context, manager, manager.getAppWidgetIds(ComponentName(context, WidgetProvider::class.java)))
        }
    }
}
