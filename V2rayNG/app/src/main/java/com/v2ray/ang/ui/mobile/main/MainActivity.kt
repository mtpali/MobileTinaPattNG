package com.v2ray.ang.ui.mobile.main

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.ProfileActionPolicy
import com.v2ray.ang.R
import com.v2ray.ang.core.LauncherManager
import com.v2ray.ang.core.SmartConnectRunner
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.enums.EConfigType
import com.v2ray.ang.enums.PermissionType
import com.v2ray.ang.extension.toast
import com.v2ray.ang.extension.toastSuccess
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.MobileTinaResetManager
import com.v2ray.ang.helper.QRCodeScanContract
import com.v2ray.ang.ui.mobile.AboutActivity
import com.v2ray.ang.ui.mobile.BackupActivity
import com.v2ray.ang.ui.mobile.CheckUpdateActivity
import com.v2ray.ang.ui.mobile.LogcatActivity
import com.v2ray.ang.ui.mobile.PerAppProxyActivity
import com.v2ray.ang.ui.mobile.RoutingSettingActivity
import com.v2ray.ang.ui.mobile.SettingsActivity
import com.v2ray.ang.ui.mobile.SubSettingActivity
import com.v2ray.ang.ui.mobile.UserAssetActivity
import com.v2ray.ang.ui.mobile.base.HelperBaseComponentActivity
import com.v2ray.ang.ui.mobile.main.component.MainDestination
import com.v2ray.ang.ui.mobile.main.component.MainScreen
import com.v2ray.ang.ui.mobile.server.ProfileEditorResult
import com.v2ray.ang.ui.mobile.server.ServerAetherActivity
import com.v2ray.ang.ui.mobile.server.ServerCustomConfigActivity
import com.v2ray.ang.ui.mobile.server.ServerGroupActivity
import com.v2ray.ang.ui.mobile.server.ServerHttpActivity
import com.v2ray.ang.ui.mobile.server.ServerHysteria2Activity
import com.v2ray.ang.ui.mobile.server.ServerMasqueActivity
import com.v2ray.ang.ui.mobile.server.ServerProxyChainActivity
import com.v2ray.ang.ui.mobile.server.ServerShadowsocksActivity
import com.v2ray.ang.ui.mobile.server.ServerSocksActivity
import com.v2ray.ang.ui.mobile.server.ServerTrojanActivity
import com.v2ray.ang.ui.mobile.server.ServerVlessActivity
import com.v2ray.ang.ui.mobile.server.ServerVmessActivity
import com.v2ray.ang.ui.mobile.server.ServerWireguardActivity
import com.v2ray.ang.ui.mobile.main.component.FirstUseNotice
import com.v2ray.ang.ui.tv.main.TvMainActivity
import com.v2ray.ang.ui.q
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import com.v2ray.ang.util.readBytesLimited
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val FIRST_USE_NOTICE_SEEN = "product_first_use_notice_seen"
private const val FIRST_USE_PERMISSIONS_DONE = "product_first_use_permissions_done"
private const val FIRST_USE_SYSTEM_DIALOG = "product_first_use_system_dialog"

open class MainActivity : HelperBaseComponentActivity() {
    private var smartConnectJob: Job? = null
    private val autoButton = AutoButtonTaps()
    private var smartPermissionPending = false
    private var resetConfirmationVisible by mutableStateOf(false)
    private var resetFailed by mutableStateOf(false)
    private var offlineNoticeVisible by mutableStateOf(false)
    private var subscriptionRefreshCheck: Job? = null
    private var noticeLinks by mutableStateOf<List<Pair<String, String>>?>(null)
    private var firstUseSystemDialog = false

    private val firstUseCamera =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { requestFirstUseVpn() }

    // First-use consent only prepares Android's permission. Connection starts on user action.
    private val firstUseVpn =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { finishFirstUse() }

    /** PattNG: whether this screen hands over to the TV screen, see [televisionDestination]. */
    private var forwardingToTv = false

    /**
     * PattNG: the TV screen, when the phone's main screen opens on a TV, as from the notification, after an import or
     * from the scanner shortcut (upstream opens it from the TV launcher alone), with the intent's extras, so that an
     * import's refresh (EXTRA_REFRESH_AFTER_IMPORT) reaches it too; null on other devices, and for [TvMainActivity].
     */
    private fun televisionDestination(): Intent? {
        if (this is TvMainActivity) return null
        val isTelevision = resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
        return if (isTelevision) Intent(this, TvMainActivity::class.java).putExtras(intent) else null
    }

    protected val mainViewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application)
    }

    private val qrScanner = registerForActivityResult(QRCodeScanContract()) { text ->
        if (text != null) mainViewModel.onAction(MainAction.ImportBatchConfig(text))
    }

    private val requestVpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == RESULT_OK) startV2Ray()
        }

    private val requestSmartVpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val pending = smartPermissionPending
            smartPermissionPending = false
            if (pending && it.resultCode == RESULT_OK) handleSmartConnect()
        }

    private val profileEditorLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val data = result.data ?: return@registerForActivityResult
            val action = data.getStringExtra(ProfileEditorResult.EXTRA_ACTION)
                ?: return@registerForActivityResult
            if (action != ProfileEditorResult.ACTION_SAVED &&
                action != ProfileEditorResult.ACTION_DELETED
            ) return@registerForActivityResult
            val restartService = data.getBooleanExtra(
                ProfileEditorResult.EXTRA_RESTART_SERVICE, false
            )
            val selectedProfileSaved = action == ProfileEditorResult.ACTION_SAVED &&
                    data.getStringExtra(ProfileEditorResult.EXTRA_GUID) == mainViewModel.uiState.value.selectedGuid
            mainViewModel.onAction(MainAction.RefreshGroups)
            if (restartService || selectedProfileSaved) LauncherManager.restartService(this)
        }

    protected val settingsActivityLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val restartService = SettingsChangeManager.consumeRestartService()
            val refreshGroups = SettingsChangeManager.consumeSetupGroupTab()
            mainViewModel.refreshUiSettings()
            if (refreshGroups) mainViewModel.onAction(MainAction.RefreshGroups)
            if (restartService) LauncherManager.restartService(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        val destination = televisionDestination()
        forwardingToTv = destination != null
        super.onCreate(savedInstanceState)
        if (destination != null) {
            startActivity(destination)
            finish()
            return
        }
        mainViewModel.onAction(MainAction.Initialize)
        handleImportIntent(intent)

        firstUseSystemDialog = savedInstanceState?.getBoolean(FIRST_USE_SYSTEM_DIALOG) == true
        if (!firstUseSystemDialog) {
            lifecycleScope.launch {
                val seen = withContext(Dispatchers.IO) { MmkvManager.decodeSettingsBool(FIRST_USE_NOTICE_SEEN, false) }
                if (seen) {
                    continueFirstUse()
                } else {
                    noticeLinks = withContext(Dispatchers.IO) { listOf(q.a(9) to q.a(0), q.a(10) to q.a(1)) }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(FIRST_USE_SYSTEM_DIALOG, firstUseSystemDialog)
        super.onSaveInstanceState(outState)
    }

    private fun dismissFirstUseNotice() {
        if (noticeLinks == null) return
        noticeLinks = null
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { MmkvManager.encodeSettings(FIRST_USE_NOTICE_SEEN, true) }
            continueFirstUse()
        }
    }

    private suspend fun continueFirstUse() {
        val done = withContext(Dispatchers.IO) { MmkvManager.decodeSettingsBool(FIRST_USE_PERMISSIONS_DONE, false) }
        when {
            done -> checkAndRequestPermission(PermissionType.POST_NOTIFICATIONS) {}
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED ->
                requestFirstUseVpn()
            else -> {
                firstUseSystemDialog = true
                firstUseCamera.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private fun requestFirstUseVpn() {
        firstUseSystemDialog = false
        lifecycleScope.launch {
            val vpnMode = withContext(Dispatchers.IO) { SettingsManager.isVpnMode() }
            val intent = if (vpnMode) VpnService.prepare(this@MainActivity) else null
            if (intent == null) {
                finishFirstUse()
            } else {
                firstUseSystemDialog = true
                firstUseVpn.launch(intent)
            }
        }
    }

    private fun finishFirstUse() {
        firstUseSystemDialog = false
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { MmkvManager.encodeSettings(FIRST_USE_PERMISSIONS_DONE, true) }
            checkAndRequestPermission(PermissionType.POST_NOTIFICATIONS) {}
        }
    }

    override fun onStart() {
        super.onStart()
        // The service can have gone away while the screen was not shown, without a word if its process died.
        mainViewModel.onAction(MainAction.RefreshServiceState)
    }

    override fun onResume() {
        super.onResume()
        if (!forwardingToTv && this !is TvMainActivity) requestSubscriptionRefresh(automatic = true)
    }

    override fun onPause() {
        cancelQueuedReconnect()
        subscriptionRefreshCheck?.cancel()
        offlineNoticeVisible = false
        super.onPause()
    }

    private fun requestSubscriptionRefresh(automatic: Boolean) {
        if (subscriptionRefreshCheck?.isActive == true || mainViewModel.isRefreshingSubscriptions.value) return
        subscriptionRefreshCheck = lifecycleScope.launch {
            val connected = withContext(Dispatchers.IO) {
                if (automatic && !MmkvManager.decodeSettingsBool(FIRST_USE_PERMISSIONS_DONE, false)) {
                    return@withContext null
                }
                val manager = getSystemService(ConnectivityManager::class.java)
                val capabilities = manager?.getNetworkCapabilities(manager.activeNetwork)
                capabilities?.let {
                    it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                } ?: false
            }
            if (connected == true) mainViewModel.refreshSubscriptionsInForeground(automatic)
            else if (connected == false) offlineNoticeVisible = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleImportIntent(intent)
    }

    private fun handleImportIntent(intent: Intent) {
        if (!intent.getBooleanExtra(AppConfig.EXTRA_REFRESH_AFTER_IMPORT, false)) return
        val groupId = intent.getStringExtra(AppConfig.EXTRA_IMPORTED_GROUP)
        intent.removeExtra(AppConfig.EXTRA_REFRESH_AFTER_IMPORT)
        intent.removeExtra(AppConfig.EXTRA_IMPORTED_GROUP)
        mainViewModel.refreshAfterImport(groupId)
    }

    @Composable
    override fun ScreenContent() {
        if (forwardingToTv) return
        BackHandler { moveTaskToBack(false) }
        MainContent(mainViewModel, ::handleMainAction, ::navigateTo)
        noticeLinks?.let { links ->
            FirstUseNotice(
                links = links,
                onOpen = { url -> Utils.openUri(this, url) },
                onDismiss = ::dismissFirstUseNotice,
            )
        }
        if (offlineNoticeVisible) {
            LaunchedEffect(Unit) {
                delay(3_000L)
                offlineNoticeVisible = false
            }
            AlertDialog(
                onDismissRequest = { offlineNoticeVisible = false },
                text = { Text(stringResource(R.string.product_enable_internet)) },
                confirmButton = {},
            )
        }
        if (resetFailed) {
            AlertDialog(
                onDismissRequest = { resetFailed = false },
                text = { Text(stringResource(R.string.product_reset_failed)) },
                confirmButton = {
                    TextButton(onClick = { resetFailed = false }) { Text(stringResource(R.string.action_ok)) }
                },
            )
        }
        if (resetConfirmationVisible) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AlertDialog(
                    onDismissRequest = { resetConfirmationVisible = false },
                    title = { Text(stringResource(R.string.product_reset_vpn)) },
                    text = { Text(stringResource(R.string.product_confirm_reset_vpn)) },
                    confirmButton = {
                        TextButton(onClick = ::resetVpnData) { Text(stringResource(R.string.product_reset_vpn)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { resetConfirmationVisible = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    },
                )
            }
        }
    }

    @Composable
    protected open fun MainContent(
        mainViewModel: MainViewModel,
        onAction: (MainAction) -> Unit,
        onNavigate: (MainDestination) -> Unit
    ) {
        MainScreen(mainViewModel, onAction, onNavigate) { requestSubscriptionRefresh(automatic = false) }
    }

    private fun handleMainAction(action: MainAction) {
        when (action) {
            MainAction.TestAllServers, MainAction.TestRealAllServers, MainAction.CancelTesting,
            MainAction.Exit, MainAction.RestartService, is MainAction.SelectGroup, is MainAction.SelectServer -> cancelSmartConnect()
            else -> Unit
        }
        when (action) {
            MainAction.AutoButton -> handleAutoButton()
            MainAction.ToggleService -> {
                cancelQueuedReconnect()
                handleFabAction()
            }
            MainAction.SmartConnect -> {
                cancelQueuedReconnect()
                handleSmartConnect()
            }
            MainAction.TestCurrentServer -> handleLayoutTestClick()
            MainAction.ImportQRcode -> qrScanner.launch(Unit)
            MainAction.ImportConfigLocal -> importConfigLocal()
            is MainAction.ImportManually -> importManually(action.type)
            MainAction.RestartService -> LauncherManager.restartServiceOrStart(this, ::requestServiceStart)
            MainAction.LocateSelectedServer -> mainViewModel.triggerLocateSelectedServer()
            MainAction.Exit -> {
                LauncherManager.stopService(this)
                finishAndRemoveTask()
            }

            is MainAction.SelectServer -> setSelectServer(action.guid)
            is MainAction.EditServer -> editServer(action.guid, action.profile)
            is MainAction.CopyDonationAddress -> copyDonationAddress(action.address)
            MainAction.OpenAuthorTelegram -> Utils.openUri(this, AppConfig.AUTHOR_TELEGRAM_URL)
            else -> mainViewModel.onAction(action)
        }
    }

    /** PattNG: puts a donation address on the clipboard just as the Donate dialog shows it. */
    private fun copyDonationAddress(address: String) {
        Utils.setClipboard(this, address)
        toastSuccess(R.string.toast_success)
    }

    private fun navigateTo(destination: MainDestination) {
        val intent = when (destination) {
            MainDestination.Subscriptions -> Intent(this, SubSettingActivity::class.java)
            MainDestination.PerAppProxy -> Intent(this, PerAppProxyActivity::class.java)
            MainDestination.Routing -> Intent(this, RoutingSettingActivity::class.java)
            MainDestination.UserAssets -> Intent(this, UserAssetActivity::class.java)
            MainDestination.Settings -> Intent(this, SettingsActivity::class.java)
            MainDestination.Logcat -> Intent(this, LogcatActivity::class.java)
            MainDestination.CheckUpdate -> Intent(this, CheckUpdateActivity::class.java)
            MainDestination.BackupRestore -> Intent(this, BackupActivity::class.java)
            MainDestination.About -> Intent(this, AboutActivity::class.java)
            MainDestination.ResetVpn -> {
                resetConfirmationVisible = true
                return
            }
            MainDestination.TelegramChannel -> {
                Utils.openTelegram(this, q.a(3))
                return
            }
        }
        settingsActivityLauncher.launch(intent)
    }

    private fun resetVpnData() {
        resetConfirmationVisible = false
        cancelSmartConnect()
        mainViewModel.cancelAllPing()
        lifecycleScope.launch {
            if (MobileTinaResetManager.reset(applicationContext)) {
                mainViewModel.setupGroupTab(forceRefresh = true)
                mainViewModel.onAction(MainAction.RefreshServiceState)
            } else {
                resetFailed = true
            }
        }
    }

    private fun handleAutoButton() {
        val state = mainViewModel.uiState.value
        when (autoButton.tap(SystemClock.uptimeMillis(), state.isRunning, state.autoStop)) {
            AutoButtonTaps.Action.STOP -> stopFromAuto()
            AutoButtonTaps.Action.QUEUE -> mainViewModel.setAutoStop(AutoStop.RECONNECT)
            AutoButtonTaps.Action.UNQUEUE -> cancelQueuedReconnect()
            AutoButtonTaps.Action.TOGGLE -> handleSmartConnect()
            AutoButtonTaps.Action.IGNORE -> Unit
        }
    }

    private fun cancelQueuedReconnect() {
        if (mainViewModel.uiState.value.autoStop == AutoStop.RECONNECT) {
            mainViewModel.setAutoStop(AutoStop.STOPPING)
        }
    }

    private fun stopFromAuto() {
        cancelSmartConnect()
        lifecycleScope.launch {
            mainViewModel.setAutoStop(AutoStop.STOPPING)
            val ready = try {
                mainViewModel.awaitAutoStop(
                    stop = { LauncherManager.stopService(this@MainActivity) },
                    awaitCleanup = {
                        withContext(Dispatchers.IO) {
                            while (MmkvManager.decodeSettingsBool(AppConfig.CACHE_SERVICE_RUNNING)) delay(50L)
                        }
                    },
                )
            } catch (cancelled: CancellationException) {
                mainViewModel.setAutoStop(AutoStop.IDLE)
                throw cancelled
            } catch (error: Exception) {
                LogUtil.w(AppConfig.TAG, "Auto: waiting for tunnel shutdown failed", error)
                false
            }
            val state = mainViewModel.uiState.value
            mainViewModel.setAutoStop(AutoStop.IDLE)
            if (!ready) {
                mainViewModel.onAction(MainAction.RefreshServiceState)
                if (state.autoStop == AutoStop.RECONNECT) mainViewModel.updateSmartConnect(false, failed = true)
            } else if (state.autoStop == AutoStop.RECONNECT && !state.isRunning && !isFinishing && !isDestroyed) {
                handleSmartConnect()
            }
        }
    }

    private fun cancelSmartConnect() {
        cancelQueuedReconnect()
        smartPermissionPending = false
        if (smartConnectJob?.isActive == true) {
            smartConnectJob?.cancel()
            mainViewModel.updateSmartConnect(false)
            mainViewModel.cancelAllPing()
        }
        smartConnectJob = null
    }

    private fun handleSmartConnect() {
        if (mainViewModel.uiState.value.isRunning) {
            handleFabAction()
            return
        }
        if (smartConnectJob?.isActive == true || smartPermissionPending) {
            cancelSmartConnect()
            return
        }
        if (SettingsManager.isVpnMode()) {
            val permission = VpnService.prepare(this)
            if (permission != null) {
                smartPermissionPending = true
                requestSmartVpnPermission.launch(permission)
                return
            }
        }
        mainViewModel.updateSmartConnect(true)
        val job = lifecycleScope.launch(start = CoroutineStart.LAZY) {
            try {
                mainViewModel.awaitSmartProfiles()
                val group = mainViewModel.uiState.value.selectedGroupId
                val runtime = object : SmartConnectRunner.Runtime {
                    private var activeBatch = 0L
                    override suspend fun servers() = mainViewModel.smartServerGuids()
                    override fun probeEnded() = mainViewModel.smartProbeEnded(activeBatch)
                    override fun startProbe(batchId: Long, servers: List<String>, retry: Boolean) {
                        activeBatch = batchId
                        mainViewModel.testAllRealPing(smartBatch = batchId, smartGuids = servers, smartRetry = retry)
                    }
                    override fun probeStarted(batchId: Long) = mainViewModel.smartProbeStarted(batchId)
                    override fun results() = mainViewModel.smartProbeResults()
                    override fun cancelProbe() = mainViewModel.cancelSmartProbe(activeBatch)
                    override suspend fun startSelected(guid: String) {
                        check(mainViewModel.uiState.value.selectedGroupId == group && guid in mainViewModel.smartServerGuids())
                        mainViewModel.updateSelectedGuid(guid)
                        check(startV2Ray())
                    }
                    override fun isRunning() = mainViewModel.uiState.value.isRunning
                    override fun now() = SystemClock.elapsedRealtime()
                    override suspend fun pause(millis: Long) = delay(millis)
                }
                when (SmartConnectRunner(runtime).run(SystemClock.elapsedRealtime())) {
                    SmartConnectRunner.Result.CONNECTED -> Unit
                    else -> {
                        mainViewModel.updateSmartConnect(false, failed = true)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.w(AppConfig.TAG, "Smart Connect failed: " + error.javaClass.simpleName)
                mainViewModel.updateSmartConnect(false, failed = true)
            } finally {
                if (smartConnectJob == currentCoroutineContext()[Job]) {
                    mainViewModel.updateSmartConnect(false)
                }
            }
        }
        smartConnectJob = job
        job.start()
    }

    private fun handleFabAction() {
        if (smartConnectJob?.isActive == true || smartPermissionPending) {
            cancelSmartConnect()
            if (!mainViewModel.uiState.value.isRunning) {
                LauncherManager.stopService(this)
                return
            }
        }
        if (mainViewModel.uiState.value.isRunning) {
            LauncherManager.stopService(this)
            // A service whose process died takes no stop and answers nothing; asking for its state right
            // after lets that silence show the screen as stopped instead of leaving it connected.
            mainViewModel.onAction(MainAction.RefreshServiceState)
        } else {
            requestServiceStart()
        }
    }

    private fun requestServiceStart() {
        if (!SettingsManager.isVpnMode()) {
            startV2Ray()
            return
        }
        val intent = VpnService.prepare(this)
        if (intent == null) startV2Ray() else requestVpnPermission.launch(intent)
    }

    private fun handleLayoutTestClick() {
        mainViewModel.testSelectedServer()
    }

    private fun startV2Ray(): Boolean {
        if (mainViewModel.uiState.value.selectedGuid.isNullOrEmpty()) {
            mainViewModel.updateSmartConnect(false, failed = true)
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN
        ) {
            checkAndRequestPermission(PermissionType.ACCESS_LOCAL_NETWORK) {}
        }
        return LauncherManager.startServiceFromToggle(this)
    }

    private fun importManually(createConfigType: Int) {
        val intent = when (createConfigType) {
            EConfigType.POLICYGROUP.value -> Intent(this, ServerGroupActivity::class.java)
            EConfigType.PROXYCHAIN.value -> Intent(this, ServerProxyChainActivity::class.java)
            EConfigType.VMESS.value -> Intent(this, ServerVmessActivity::class.java)
            EConfigType.VLESS.value -> Intent(this, ServerVlessActivity::class.java)
            EConfigType.SHADOWSOCKS.value -> Intent(this, ServerShadowsocksActivity::class.java)
            EConfigType.SOCKS.value -> Intent(this, ServerSocksActivity::class.java)
            EConfigType.HTTP.value -> Intent(this, ServerHttpActivity::class.java)
            EConfigType.TROJAN.value -> Intent(this, ServerTrojanActivity::class.java)
            EConfigType.WIREGUARD.value -> Intent(this, ServerWireguardActivity::class.java)
            EConfigType.HYSTERIA2.value -> Intent(this, ServerHysteria2Activity::class.java)
            EConfigType.MASQUE.value -> Intent(this, ServerMasqueActivity::class.java)
            EConfigType.AETHER.value -> Intent(this, ServerAetherActivity::class.java)
            else -> Intent(this, ServerHttpActivity::class.java).apply {
                putExtra("createConfigType", createConfigType)
            }
        }.apply {
            putExtra("subscriptionId", mainViewModel.uiState.value.selectedGroupId)
        }
        profileEditorLauncher.launch(intent)
    }

    private fun importConfigLocal() {
        launchFileChooser { uri ->
            if (uri == null) return@launchFileChooser
            lifecycleScope.launch {
                try {
                    val text = withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)?.use { it.readBytesLimited(8 * 1024 * 1024).toString(Charsets.UTF_8) }
                    } ?: return@launch
                    mainViewModel.onAction(MainAction.ImportBatchConfig(text))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    LogUtil.w(AppConfig.TAG, "Local import failed: " + e.javaClass.simpleName)
                    toast(R.string.toast_failure)
                }
            }
        }
    }

    private fun editServer(guid: String, profile: ProfileItem) {
        if (!ProfileActionPolicy.allowsProfile(guid)) return
        val activityClass = when (profile.configType) {
            EConfigType.CUSTOM, EConfigType.CUSTOM_OUTBOUND -> ServerCustomConfigActivity::class.java
            EConfigType.POLICYGROUP -> ServerGroupActivity::class.java
            EConfigType.PROXYCHAIN -> ServerProxyChainActivity::class.java
            EConfigType.VMESS -> ServerVmessActivity::class.java
            EConfigType.VLESS -> ServerVlessActivity::class.java
            EConfigType.SHADOWSOCKS -> ServerShadowsocksActivity::class.java
            EConfigType.SOCKS -> ServerSocksActivity::class.java
            EConfigType.HTTP -> ServerHttpActivity::class.java
            EConfigType.TROJAN -> ServerTrojanActivity::class.java
            EConfigType.WIREGUARD -> ServerWireguardActivity::class.java
            EConfigType.HYSTERIA2 -> ServerHysteria2Activity::class.java
            EConfigType.MASQUE -> ServerMasqueActivity::class.java
            EConfigType.AETHER -> ServerAetherActivity::class.java
            else -> ServerHttpActivity::class.java
        }
        val intent = Intent(this, activityClass).apply {
            putExtra("guid", guid)
            putExtra("isRunning", mainViewModel.uiState.value.isRunning)
            putExtra("createConfigType", profile.configType.value)
            putExtra("subscriptionId", mainViewModel.uiState.value.selectedGroupId)
        }
        profileEditorLauncher.launch(intent)
    }

    private fun setSelectServer(guid: String) {
        val selected = mainViewModel.uiState.value.selectedGuid
        if (guid != selected) {
            mainViewModel.updateSelectedGuid(guid)
            if (mainViewModel.isExpiryProfile(guid)) {
                if (mainViewModel.uiState.value.isRunning) LauncherManager.stopService(this)
            } else {
                LauncherManager.restartService(this)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BUTTON_B) {
            moveTaskToBack(false)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
