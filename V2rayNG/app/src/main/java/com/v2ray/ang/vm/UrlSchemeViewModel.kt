package com.v2ray.ang.vm

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.viewModelScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class UrlSchemeViewModel(application: Application) : BaseViewModel(application) {

    sealed interface UrlSchemeViewModelEvent : ViewModelEvent {
        data class ImportFinished(val imported: Boolean, val groupId: String? = null) : UrlSchemeViewModelEvent
    }

    fun importFromIntent(source: Intent) {
        viewModelScope.launch {
            val uri = source.data
            val text = when (source.action) {
                Intent.ACTION_SEND -> source.getStringExtra(Intent.EXTRA_TEXT).takeIf { source.type == "text/plain" }
                Intent.ACTION_VIEW -> when (uri?.host) {
                    "install-config", "install-sub" -> uri.getQueryParameter("url")
                    else -> {
                        toastError(R.string.toast_failure)
                        _viewModelEvent.send(UrlSchemeViewModelEvent.ImportFinished(false))
                        return@launch
                    }
                }

                else -> null
            }
            if (text.isNullOrEmpty()) {
                _viewModelEvent.send(UrlSchemeViewModelEvent.ImportFinished(false))
                return@launch
            }

            val (result, groupId) = withContext(Dispatchers.IO) {
                val fragment = uri?.fragment.takeIf { source.action == Intent.ACTION_VIEW }
                val config = if (!fragment.isNullOrEmpty() && Uri.parse(text).fragment.isNullOrEmpty()) {
                    "$text#$fragment"
                } else text
                val existingGroups = MmkvManager.decodeSubscriptions().mapTo(hashSetOf()) { it.guid }
                val result = AngConfigManager.importBatchConfig(config, AppConfig.DEFAULT_SUBSCRIPTION_ID, true)
                val groupId = when {
                    result.profileCount > 0 -> AppConfig.DEFAULT_SUBSCRIPTION_ID
                    result.subscriptionCount > 0 -> MmkvManager.decodeSubscriptions().firstOrNull { it.guid !in existingGroups }?.guid
                    else -> null
                }
                result to groupId
            }
            when {
                result.importedExpiry -> Unit
                result.profileCount > 0 -> toast(getString(R.string.title_import_config_count, result.profileCount))
                result.subscriptionCount > 0 -> toast(R.string.import_subscription_success)
                else -> toastError(R.string.import_subscription_failure)
            }
            val imported = result.profileCount > 0 || result.subscriptionCount > 0
            _viewModelEvent.send(UrlSchemeViewModelEvent.ImportFinished(imported, groupId))
        }
    }
}
