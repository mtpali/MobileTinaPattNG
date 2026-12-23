package com.v2ray.ang.service

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.RealPingEvent
import com.v2ray.ang.dto.RealPingResult
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.extension.serializable
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import java.util.concurrent.ConcurrentHashMap

class CoreTestService : Service() {

    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(newBase?.let(AppLocaleManager::localizedContext))
    }

    // manage active batch workers so each batch is independent and cancellable
    private val mainHandler = Handler(Looper.getMainLooper())
    private var latestStartId = 0
    private val activeWorkers = ConcurrentHashMap<RealPingWorkerService, String>()
    private val requestCancellation = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getIntExtra("key", 0) != AppConfig.MSG_MEASURE_CONFIG_CANCEL) return
            val requestId = intent.getStringExtra(MessageHelper.EXTRA_REQUEST_ID)?.takeIf(String::isNotEmpty) ?: return
            cancelWorkers(requestId)
            if (activeWorkers.isEmpty()) stopSelfResult(latestStartId)
        }
    }

    /**
     * Initializes the V2Ray environment.
     */
    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(
            this, requestCancellation, IntentFilter(AppConfig.BROADCAST_ACTION_TEST_COMMAND),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /**
     * Binds the service.
     * @param intent The intent.
     * @return The binder.
     */
    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    /**
     * Cleans up resources when the service is destroyed.
     */
    override fun onDestroy() {
        LogUtil.i(AppConfig.TAG, "CoreTestService is being destroyed, cancelling ${activeWorkers.size} active workers")
        cancelWorkers()
        unregisterReceiver(requestCancellation)
        super.onDestroy()
    }

    /**
     * Handles the start command for the service.
     * @param intent The intent.
     * @param flags The flags.
     * @param startId The start ID.
     * @return The start mode.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        val requestId = intent?.getStringExtra(MessageHelper.EXTRA_REQUEST_ID).orEmpty()
        val message = intent?.serializable<TestServiceMessage>("content")
        if (message == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        when (message.key) {
            AppConfig.MSG_MEASURE_CONFIG_START -> {
                try {
                    CoreNativeManager.initCoreEnv(this)
                    handleMeasureStart(message, startId, requestId)
                } catch (e: Exception) {
                    failStart(requestId, startId, e)
                } catch (e: LinkageError) {
                    failStart(requestId, startId, e)
                }
            }
            AppConfig.MSG_MEASURE_CONFIG_CANCEL -> handleMeasureCancel()
            else -> {
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun failStart(requestId: String, startId: Int, error: Throwable) {
        LogUtil.w(AppConfig.TAG, "Delay service initialization failed: ${error.javaClass.simpleName}")
        MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_CANCEL, "", requestId)
        if (activeWorkers.isEmpty()) {
            stopSelfResult(startId)
        }
    }

    private fun handleMeasureStart(message: TestServiceMessage, startId: Int, requestId: String) {
        LogUtil.i(AppConfig.TAG, "CoreTestService starting worker   subscription ${message.subscriptionId}")

        val dataGeneration = MmkvManager.dataWriteGeneration()
        val guidsList = when {
            message.serverGuids.isNotEmpty() -> message.serverGuids
            message.subscriptionId.isNotEmpty() -> MmkvManager.decodeServerList(message.subscriptionId)
            else -> MmkvManager.decodeAllServerList()
        }

        if (guidsList.isNotEmpty()) {
            lateinit var worker: RealPingWorkerService
            worker = RealPingWorkerService(
                context = this,
                guids = guidsList,
                onlyTcp = message.onlyTcp,
                smartProbe = message.smartBatchId != null,
                smartRetry = message.smartBatchId != null && message.smartRetry,
                onEvent = { event ->
                    mainHandler.post {
                        if (activeWorkers.containsKey(worker)) {
                            handleWorkerEvent(event, message, requestId, dataGeneration) { activeWorkers.remove(worker) }
                        }
                    }
                }
            )
            activeWorkers[worker] = requestId
            message.smartBatchId?.let { batch ->
                MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_NOTIFY,
                    TestServiceMessage.SMART_BATCH_STARTED_PREFIX + batch, requestId)
            }
            worker.start()
        } else {
            MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_CANCEL, "", requestId)
            if (activeWorkers.isEmpty()) {
                stopSelfResult(startId)
            }
        }
    }

    private fun handleWorkerEvent(event: RealPingEvent, message: TestServiceMessage, requestId: String, dataGeneration: Long, onWorkerDone: () -> Unit) {
        when (event) {
            is RealPingEvent.Progress -> {
                                MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_NOTIFY, event.text, requestId)
            }

            is RealPingEvent.Result -> {
                MmkvManager.encodeServerTestDelayMillis(event.guid, event.delayMillis, dataGeneration)
                MessageHelper.sendMsg2UI(
                    this,
                    AppConfig.MSG_MEASURE_CONFIG_SUCCESS,
                    RealPingResult(event.guid, event.delayMillis),
                    requestId,
                )
            }

            is RealPingEvent.Finish -> {
                if (message.smartBatchId == null && message.subscriptionId.isNotEmpty()) {
                    if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_REMOVE_INVALID_AFTER_TEST, false)) {
                        AngConfigManager.removeInvalidServer(message.subscriptionId)
                    }

                    if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_SORT_AFTER_TEST, false)) {
                        AngConfigManager.sortByTestResultsForSub(message.subscriptionId)
                    }
                }

                MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_FINISH, event.status, requestId)
                onWorkerDone()
                if (activeWorkers.isEmpty()) {
                    stopSelfResult(latestStartId)
                }
            }
        }
    }

    private fun handleMeasureCancel() {
        LogUtil.i(AppConfig.TAG, "CoreTestService received cancel message, cancelling ${activeWorkers.size} active workers")
        cancelWorkers()
        stopSelf()
    }

    private fun cancelWorkers(onlyRequestId: String? = null) {
        // Reply for each cancelled request, never for a newer UI request that has not started here.
        activeWorkers.entries.toList().forEach { (worker, requestId) ->
            if ((onlyRequestId == null || requestId == onlyRequestId) && activeWorkers.remove(worker, requestId)) {
                worker.cancel()
                MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_CANCEL, "", requestId)
            }
        }
    }
}
