package com.v2ray.ang.vm

import android.app.Application
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.SubscriptionUpdateResult
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SubscriptionUpdateViewModel(
    application: Application,
    private val source: SubscriptionListSource,
) : BaseViewModel(application) {

    constructor(application: Application) : this(application, SubEditRepository())

    /** PattNG: the updates run here, which the screen shows its progress line for, see [showingProgress]. */
    private var updatesRunning = 0

    /**
     * Updates the subscription of [subId] at once, as its refresh button asks, or all of them when null, without tests;
     * [onLoadingStateChanged] shows the progress of one run here, and [onUpdated] follows an update. PattNG: the
     * subscriptions as [storedSubscriptions] reads them, the list's once what it asked to store before is stored, else as
     * [source] reads them. The update ends even when the screen closes meanwhile.
     */
    fun updateSubscriptionsOnly(
        subId: String? = null,
        onLoadingStateChanged: ((Boolean) -> Unit)? = null,
        onUpdated: (() -> Unit)? = null,
        storedSubscriptions: (suspend () -> List<SubscriptionCache>)? = null,
    ) {
        val stored = storedSubscriptions ?: source::loadSubscriptions
        viewModelScope.launch {
            try {
                val result = withContext(NonCancellable) {
                    showingProgress(onLoadingStateChanged) {
                        withContext(Dispatchers.IO) {
                            updateConfigs(subId, stored).also {
                                // Usage and expiry can change even when the profile list is identical.
                                if (it.successCount > 0) MessageHelper.sendMsg2UI(app, AppConfig.MSG_SERVERS_CHANGED, "")
                            }
                        }
                    }
                }

                when {
                    result.successCount + result.failureCount + result.skipCount == 0 ->
                        toast(R.string.title_update_subscription_no_subscription)

                    result.successCount > 0 && result.failureCount + result.skipCount == 0 ->
                        toast(
                            getQuantityString(
                                R.plurals.title_update_config_count,
                                result.configCount,
                                result.configCount,
                            )
                        )

                    else ->
                        toast(
                            getString(
                                R.string.title_update_subscription_result,
                                result.configCount,
                                result.successCount,
                                result.failureCount,
                                result.skipCount
                            )
                        )
                }
                onUpdated?.invoke()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Subscription update failed", e)
                toastError(R.string.toast_failure)
            }
        }
    }

    /**
     * PattNG: runs [work] while the screen shows its progress line, see [onLoadingStateChanged], counted, so that an
     * update ending, or a start that shows none, does not hide the line of another that runs.
     */
    private suspend fun <T> showingProgress(onLoadingStateChanged: ((Boolean) -> Unit)?, work: suspend () -> T): T {
        if (updatesRunning++ == 0) onLoadingStateChanged?.invoke(true)
        try {
            return work()
        } finally {
            if (--updatesRunning == 0) onLoadingStateChanged?.invoke(false)
        }
    }

    /**
     * The configs of the subscription of [subId] updated, or of all the subscriptions when null. PattNG: the one
     * subscription as [stored] reads it.
     */
    private suspend fun updateConfigs(subId: String?, stored: suspend () -> List<SubscriptionCache>): SubscriptionUpdateResult =
        if (subId == null) {
            AngConfigManager.updateConfigViaSubAll()
        } else {
            stored().find { it.guid == subId }
                ?.let { AngConfigManager.updateConfigViaSub(it) }
                ?: SubscriptionUpdateResult()
        }
}
