package com.v2ray.ang.service

import android.app.Activity
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.core.SmartConnectRunner
import com.v2ray.ang.dto.RealPingResult
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.dto.entities.isSubscriptionRetirementMarker
import com.v2ray.ang.extension.serializable
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.util.UUID

/** Smart selection belongs to the foreground service for the current run mode. */
internal class SmartConnectServiceDelegate(private val service: Service) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val attempt = SmartConnectHandoff()
    private var selectionJob: Job? = null
    private var probeId: String? = null
    private var probeFinished = false
    private var acknowledgedBatch: Long? = null
    private val probeResults = mutableMapOf<String, Long>()
    private var stop: () -> Unit = {}
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                AppConfig.BROADCAST_ACTION_SERVICE -> handleControl(intent.getIntExtra("key", 0))
                AppConfig.BROADCAST_ACTION_ACTIVITY -> handleProbeEvent(intent)
            }
        }

        private fun handleControl(message: Int) {
            if (!attempt.isPending || CoreServiceManager.isServiceRunning()) return
            when (message) {
                AppConfig.MSG_STATE_STOP, AppConfig.MSG_CANCEL_SMART_CONNECT -> {
                    if (isOrderedBroadcast) resultCode = Activity.RESULT_OK
                    cancel()
                    stop()
                }
                AppConfig.MSG_REGISTER_CLIENT -> {
                    if (isOrderedBroadcast) resultCode = Activity.RESULT_OK
                    announcePending()
                }
            }
        }
    }

    init {
        ContextCompat.registerReceiver(
            service, receiver, IntentFilter(AppConfig.BROADCAST_ACTION_SERVICE).apply {
                addAction(AppConfig.BROADCAST_ACTION_ACTIVITY)
            }, ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /**
     * Called after entering foreground. A selected profile comes back to this same service
     * via a regular start command so Android records its normal sticky restart policy.
     */
    fun consumeStartCommand(intent: Intent?, onStop: () -> Unit, modeReady: () -> Boolean): Boolean {
        stop = onStop
        return when (intent?.action) {
            ACTION_SMART_START, ACTION_SMART_TOGGLE -> {
                if (intent.action == ACTION_SMART_TOGGLE && (attempt.isPending || CoreServiceManager.isServiceRunning())) {
                    cancel()
                    onStop()
                } else if (!attempt.isPending && !CoreServiceManager.isServiceRunning()) {
                    begin(modeReady)
                }
                true
            }
            ACTION_SMART_SELECTED -> {
                val guid = attempt.take(intent.getStringExtra(MessageHelper.EXTRA_REQUEST_ID))
                if (guid == null) {
                    if (!attempt.isPending && !CoreServiceManager.isServiceRunning()) onStop()
                    true
                } else {
                    MmkvManager.setSelectServer(guid)
                    false
                }
            }
            else -> {
                cancel(announce = false)
                false
            }
        }
    }

    private fun begin(modeReady: () -> Boolean) {
        val token = UUID.randomUUID().toString()
        attempt.begin(token)
        pendingDelegate = WeakReference(this)
        announcePending()
        selectionJob = scope.launch {
            try {
                val result = SmartConnectRunner(runtime(token, modeReady)).run(SystemClock.elapsedRealtime())
                if (attempt.owner != token) return@launch
                finish()
                when (result) {
                    SmartConnectRunner.Result.CONNECTED -> Unit
                    SmartConnectRunner.Result.NO_SERVERS -> fail(R.string.title_file_chooser)
                    else -> fail(R.string.toast_services_failure)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (attempt.owner == token) {
                    LogUtil.w(AppConfig.TAG, "Smart Connect: ${service.javaClass.simpleName} selection or handoff failed", error)
                    finish()
                    fail(R.string.toast_services_failure)
                }
            }
        }
    }

    private fun runtime(token: String, modeReady: () -> Boolean) = object : SmartConnectRunner.Runtime {
        private var groupId: String? = null

        override suspend fun servers(): List<String> = withContext(Dispatchers.IO) {
            val group = selectedGroup()
            groupId = group
            val servers = if (group.isEmpty()) MmkvManager.decodeAllServerList() else MmkvManager.decodeServerList(group)
            servers.filterNot { MmkvManager.decodeServerConfig(it)?.isSubscriptionRetirementMarker() == true }
        }

        override fun probeEnded() = probeFinished
        override fun startProbe(batchId: Long, servers: List<String>, retry: Boolean) {
            val requestId = UUID.randomUUID().toString()
            probeFinished = false
            probeId = requestId
            acknowledgedBatch = null
            probeResults.clear()
            MessageHelper.sendMsg2TestService(
                service,
                TestServiceMessage(AppConfig.MSG_MEASURE_CONFIG_START, serverGuids = servers, smartBatchId = batchId, smartRetry = retry),
                requestId,
            )
        }

        override fun probeStarted(batchId: Long) = acknowledgedBatch == batchId
        override fun results() = probeResults
        override fun cancelProbe() = cancelOwnedProbe()

        override suspend fun startSelected(guid: String) {
            withContext(Dispatchers.IO) {
                check(groupId == selectedGroup()) { "Selected group changed during Smart Connect" }
                LauncherManager.prepareSmartProfile(service, guid)
            }
            currentCoroutineContext().ensureActive()
            if (service is VpnService && VpnService.prepare(service) != null) {
                error("VPN consent was revoked during Smart Connect")
            }
            check(attempt.offer(token, guid))
            LauncherManager.completeSmartStart(service, token)
        }

        override fun isRunning() = modeReady()
        override fun now() = SystemClock.elapsedRealtime()
        override suspend fun pause(millis: Long) = delay(millis)
    }

    private fun selectedGroup() = MmkvManager.decodeSettingsString(AppConfig.CACHE_SUBSCRIPTION_ID).orEmpty()

    private fun handleProbeEvent(intent: Intent) {
        val requestId = probeId ?: return
        if (intent.getStringExtra(MessageHelper.EXTRA_REQUEST_ID) != requestId) return
        when (intent.getIntExtra("key", 0)) {
            AppConfig.MSG_MEASURE_CONFIG_CANCEL, AppConfig.MSG_MEASURE_CONFIG_FINISH -> probeFinished = true
            AppConfig.MSG_MEASURE_CONFIG_NOTIFY -> {
                val text = intent.getStringExtra("content").orEmpty()
                if (text.startsWith(TestServiceMessage.SMART_BATCH_STARTED_PREFIX)) {
                    acknowledgedBatch = text.removePrefix(TestServiceMessage.SMART_BATCH_STARTED_PREFIX).toLongOrNull()
                }
            }
            AppConfig.MSG_MEASURE_CONFIG_SUCCESS -> {
                // The request ID matched. The runner still requires this batch's acknowledgement.
                intent.serializable<RealPingResult>("content")?.let { result ->
                    probeResults[result.guid] = result.delayMillis
                }
            }
        }
    }

    private fun cancelOwnedProbe() {
        val requestId = probeId ?: return
        probeId = null
        acknowledgedBatch = null
        probeResults.clear()
        MessageHelper.cancelTestRequest(service, requestId)
    }

    private fun announcePending() =
        MessageHelper.sendMsg2UI(service, AppConfig.MSG_STATE_CONNECTING, service.getString(R.string.action_smart_connect))

    private fun fail(messageRes: Int) {
        MessageHelper.sendMsg2UI(service, AppConfig.MSG_STATE_START_FAILURE, service.getString(messageRes))
        stop()
    }

    private fun finish() {
        attempt.clear()
        if (pendingDelegate?.get() === this) pendingDelegate = null
        selectionJob = null
    }

    fun cancel(announce: Boolean = true) {
        if (!attempt.isPending) return
        selectionJob?.cancel()
        cancelOwnedProbe()
        finish()
        if (announce && !CoreServiceManager.isServiceRunning()) {
            MessageHelper.sendMsg2UI(service, AppConfig.MSG_STATE_STOP_SUCCESS, "")
        }
    }

    fun close() {
        cancel()
        scope.cancel()
        service.unregisterReceiver(receiver)
    }

    companion object {
        const val ACTION_SMART_START = AppConfig.ANG_PACKAGE + ".action.smart.start"
        const val ACTION_SMART_TOGGLE = AppConfig.ANG_PACKAGE + ".action.smart.toggle"
        const val ACTION_SMART_SELECTED = AppConfig.ANG_PACKAGE + ".action.smart.selected"

        // Written on the daemon main thread, where the AliMTP widget also runs.
        private var pendingDelegate: WeakReference<SmartConnectServiceDelegate>? = null

        fun isPendingInDaemon() = pendingDelegate?.get() != null
    }
}
