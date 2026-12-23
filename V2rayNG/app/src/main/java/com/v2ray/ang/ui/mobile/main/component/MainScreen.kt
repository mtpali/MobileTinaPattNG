package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.dto.entities.isSubscriptionRetirementMarker
import com.v2ray.ang.extension.toast
import com.v2ray.ang.extension.toastError
import com.v2ray.ang.vm.MainViewModel
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainStatus
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

// Material 3 keeps its Compose nested-scroll pull refresh behind this marker.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
    onRefreshSubscriptions: () -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val refreshingSubscriptions by mainViewModel.isRefreshingSubscriptions.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val connectingStatus = uiState.status as? MainStatus.Connecting
    val connecting = uiState.smartConnecting || connectingStatus != null
    val selectedGuid = uiState.selectedGuid
    val currentServerFlow = remember(uiState.selectedGroupId, mainViewModel) {
        mainViewModel.serversForGroup(uiState.selectedGroupId)
    }
    val currentServers by currentServerFlow.collectAsStateWithLifecycle()
    val selectedFromGroup = remember(currentServers, selectedGuid) {
        selectedGuid?.let { guid -> currentServers.firstOrNull { it.guid == guid } }
    }
    val savedSelection by produceState<ServersCache?>(
        initialValue = null, selectedGuid, selectedFromGroup == null, uiState.isTesting
    ) {
        value = if (selectedFromGroup == null && selectedGuid != null) {
            mainViewModel.readSelectedServerForDisplay(selectedGuid)
        } else null
    }
    val selectedServer = selectedFromGroup ?: savedSelection?.takeIf { it.guid == selectedGuid }
    val selectedServerName = selectedServer?.profile?.remarks.orEmpty()
    val expiredProfileSelected = selectedServer?.profile?.isSubscriptionRetirementMarker() == true
    val connectionDelay = (uiState.status as? MainStatus.ConnectionTest)?.result?.delayMillis
    val shownDelay = connectionDelay ?: selectedServer?.testDelayMillis ?: 0L
    val canTestPing = !connecting && !uiState.isTesting && (isRunning || selectedServer != null)
    val autoPingText = when {
        uiState.isTesting || connecting -> stringResource(R.string.product_ping_testing)
        shownDelay < 0L -> stringResource(R.string.product_ping_inactive)
        shownDelay > 0L || connectionDelay == 0L -> stringResource(R.string.product_ping_format, shownDelay.toString())
        else -> stringResource(R.string.product_tap_for_ping)
    }
    val pingText = when {
        uiState.isTesting || connecting -> stringResource(R.string.product_ping_testing)
        shownDelay < 0L -> stringResource(R.string.product_ping_inactive)
        shownDelay > 0L || connectionDelay == 0L -> stringResource(R.string.server_test_delay_value, shownDelay)
        else -> stringResource(R.string.product_tap_for_ping)
    }
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap

    // PattNG: a move of a profile the storage refused is told once, each refusal by its number, so that one set again
    // right after the last was told is told too; the groups are shown anew, as stored.
    val context = LocalContext.current
    val failureText = stringResource(R.string.toast_failure)
    val moveRefusal = uiState.moveRefusal
    LaunchedEffect(moveRefusal) {
        if (moveRefusal != null) {
            context.toastError(failureText)
            onAction(MainAction.MoveRefusalShown(moveRefusal))
        }
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var manualMode by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.showImportedProfiles) {
        if (uiState.showImportedProfiles) {
            manualMode = true
            mainViewModel.importedProfilesShown()
        }
    }
    var expiryNoticeShown by rememberSaveable { mutableStateOf(false) }
    val expiryMessage = stringResource(R.string.product_subscription_ended)
    LaunchedEffect(uiState.importedSubscriptionExpired) {
        if (!uiState.importedSubscriptionExpired) {
            expiryNoticeShown = false
        } else if (!expiryNoticeShown) {
            expiryNoticeShown = true
            context.toast(expiryMessage)
        }
    }
    val searchQuery = uiState.searchQuery
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showSubscriptionUpdateDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }

    var shareTarget by remember { mutableStateOf<Triple<String, ProfileItem, Boolean>?>(null) }
    val removeServer: (String, String) -> Unit = { guid, profileName ->
        if (confirmRemove) {
            showRemoveConfirm = ServerDeleteTarget(guid, profileName)
        } else {
            onAction(MainAction.RemoveServer(guid))
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { groups.size.coerceAtLeast(1) }
    )

    LaunchedEffect(manualMode, groups, uiState.selectedGroupId) {
        if (!manualMode || groups.isEmpty()) return@LaunchedEffect
        val selectedIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }
            .takeIf { it >= 0 } ?: 0
        if (!pagerState.isScrollInProgress && pagerState.settledPage != selectedIndex) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    val latestGroups by rememberUpdatedState(groups)
    val latestSelectedGroupId by rememberUpdatedState(uiState.selectedGroupId)
    // Height of the floating connection bar, so the server lists can scroll clear of it.
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(pagerState, manualMode) {
        if (!manualMode) return@LaunchedEffect
        val initialPage = latestGroups.indexOfFirst { it.id == latestSelectedGroupId }
        if (initialPage >= 0 && pagerState.settledPage != initialPage) pagerState.scrollToPage(initialPage)
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val currentGroups = latestGroups
                val settledGroup = currentGroups.getOrNull(page)?.id
                if (settledGroup != null && settledGroup != latestSelectedGroupId) {
                    onAction(MainAction.SelectGroup(settledGroup))
                }
            }
    }

    MainDialogs(
        showDelAllConfirm = showDelAllConfirm,
        onDismissDelAll = { showDelAllConfirm = false },
        onConfirmDelAll = { showDelAllConfirm = false; onAction(MainAction.RemoveAllServers) },
        showDelDuplicateConfirm = showDelDuplicateConfirm,
        onDismissDelDuplicate = { showDelDuplicateConfirm = false },
        onConfirmDelDuplicate = { showDelDuplicateConfirm = false; onAction(MainAction.RemoveDuplicateServers) },
        showDelInvalidConfirm = showDelInvalidConfirm,
        onDismissDelInvalid = { showDelInvalidConfirm = false },
        onConfirmDelInvalid = { showDelInvalidConfirm = false; onAction(MainAction.RemoveInvalidServers) },
        showRemoveConfirm = showRemoveConfirm,
        onDismissRemove = { showRemoveConfirm = null },
        onConfirmRemove = { guid -> showRemoveConfirm = null; onAction(MainAction.RemoveServer(guid)) },
        showDonate = false,
        onDismissDonate = {},
        onCopyDonationAddress = { address -> onAction(MainAction.CopyDonationAddress(address)) },
        onOpenAuthorTelegram = { onAction(MainAction.OpenAuthorTelegram) }
    )

    if (shareTarget != null) {
        val (guid, profile, more) = shareTarget!!
        ShareMethodDialog(
            guid = guid,
            profile = profile,
            more = more,
            onDismiss = { shareTarget = null },
            onAction = onAction,
            onRemove = removeServer,
            onOpenShareOptions = { shareTarget = Triple(guid, profile, false) },
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }
    if (showSubscriptionUpdateDialog) {
        SubscriptionUpdateDialog(
            initialGroupId = uiState.selectedGroupId,
            onUpdated = {
                onAction(MainAction.RefreshGroups)
                mainViewModel.refreshSelectedGuid()
            },
            onDismiss = { showSubscriptionUpdateDialog = false }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            MainDrawerContent(
                drawerState = drawerState,
                onNavigate = { route ->
                    scope.launch { drawerState.close() }
                    onNavigate(route)
                }
            )
        }
    ) {
        Scaffold(
            contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
            topBar = {
                MainTopBar(
                    isLoading = isLoading || refreshingSubscriptions,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onAction = onAction,
                    onMoreMenuAction = { action ->
                        when (action) {
                            MainMoreMenuAction.RestartService -> onAction(MainAction.RestartService)
                            MainMoreMenuAction.DeleteAll -> showDelAllConfirm = true
                            MainMoreMenuAction.DeleteDuplicate -> showDelDuplicateConfirm = true
                            MainMoreMenuAction.DeleteInvalid -> showDelInvalidConfirm = true
                            MainMoreMenuAction.ExportAll -> onAction(MainAction.ExportAll)
                            MainMoreMenuAction.LocateSelected -> onAction(MainAction.LocateSelectedServer)
                            MainMoreMenuAction.SortByTestResults -> onAction(MainAction.SortByTestResults)
                            MainMoreMenuAction.TestAll -> onAction(MainAction.TestAllServers)
                            MainMoreMenuAction.TestAllRealPing -> onAction(MainAction.TestRealAllServers)
                            MainMoreMenuAction.UpdateSubscriptions -> onAction(MainAction.UpdateSubscriptions)
                            MainMoreMenuAction.UpdateSubscriptionsMore -> showSubscriptionUpdateDialog = true
                        }
                    }
                )
            },
            floatingActionButton = {},
        ) { innerPadding ->
            val layoutDirection = LocalLayoutDirection.current


            val swipeEnabled by rememberUpdatedState(drawerState.currentValue == DrawerValue.Closed)
            val modeGesture = Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!swipeEnabled) return@awaitEachGesture
                    val threshold = 42.dp.toPx()
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.size != 1 || !swipeEnabled) break
                        val pointer = event.changes.single()
                        val movement = pointer.position - down.position
                        val nextMode = modeAfterSwipe(manualMode, movement.x, movement.y, threshold)
                        if (nextMode != null) {
                            pointer.consume()
                            manualMode = nextMode
                            break
                        }
                    } while (pointer.pressed)
                }
            }
            Column(Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()).then(modeGesture)) {
                ConnectionModeSelector(manualMode) { manualMode = it }
                if (!manualMode) {
                    val selectedGroup = groups.firstOrNull { it.id == uiState.selectedGroupId }
                    val usage = selectedGroup?.usageInfo
                    ProductAutoConnection(
                        isRunning = isRunning,
                        isConnecting = connecting,
                        connectingMessage = when {
                            connectingStatus?.message == stringResource(R.string.action_smart_connect) && !isRunning -> stringResource(R.string.product_ping_testing)
                            else -> connectingStatus?.message?.takeIf { isRunning && it.isNotBlank() }
                        },
                        hasFailed = uiState.connectionFailed,
                        subscriptionEnded = expiredProfileSelected,
                        selectedServerName = selectedServerName,
                        pingText = autoPingText,
                        canTestPing = canTestPing,
                        onToggle = { onAction(MainAction.SmartConnect) },
                        onTestPing = { onAction(MainAction.TestCurrentServer) },
                        modifier = Modifier.weight(1f)
                            .padding(bottom = innerPadding.calculateBottomPadding()),
                    ) {
                        if (usage != null) {
                            SubscriptionInfoCard(
                                info = usage,
                                modifier = Modifier.padding(top = 26.dp),
                            )
                        }
                    }
                } else Box(Modifier.weight(1f)) {
                    val dockHeight = with(LocalDensity.current) { bottomBarHeightPx.toDp() }
                    PullToRefreshBox(
                        isRefreshing = refreshingSubscriptions,
                        onRefresh = onRefreshSubscriptions,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = innerPadding.calculateStartPadding(layoutDirection),
                                end = innerPadding.calculateEndPadding(layoutDirection),
                                bottom = (dockHeight - 28.dp).coerceAtLeast(0.dp),
                            ),
                    ) {
                        if (groups.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                if (groups.size > 1 || groups.singleOrNull()?.id?.let {
                                    it.isNotEmpty()
                                } == true) {
                                    GroupTabBar(
                                        groups = groups,
                                        selectedTabIndex = pagerState.currentPage.coerceIn(0, groups.lastIndex),
                                        mainViewModel = mainViewModel,
                                        onTabLongPress = mainViewModel::shareSubscriptionHeaderQr,
                                        onTabClick = { targetIndex ->
                                            scope.launch {
                                                pagerState.navigateToPageOptimized(
                                                    targetPage = targetIndex,
                                                    animateAdjacentPage = true
                                                )
                                            }
                                        }
                                    )
                                }

                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier.fillMaxSize(),
                                    userScrollEnabled = true,
                                    beyondViewportPageCount = 1,
                                    key = { page -> groups.getOrNull(page)?.id ?: "group-page-$page" }
                                ) { page ->
                                    val group = groups.getOrNull(page) ?: return@HorizontalPager

                                    Column(Modifier.fillMaxSize()) {
                                        Box(Modifier.weight(1f)) {
                                            GroupPagerPage(
                                                groupId = group.id,
                                                mainViewModel = mainViewModel,
                                                selectedGuid = selectedGuid,
                                                locateTarget = uiState.locateTarget,
                                                doubleColumnDisplay = doubleColumnDisplay,
                                                searchQuery = searchQuery,
                                                onSelectServer = { guid -> onAction(MainAction.SelectServer(guid)) },
                                                onEditServer = { guid, profile -> onAction(MainAction.EditServer(guid, profile)) },
                                                onShareServer = { guid, profile ->
                                                    shareTarget = Triple(guid, profile, false)
                                                },
                                                onMoreServer = { guid, profile ->
                                                    shareTarget = Triple(guid, profile, true)
                                                },
                                                onRemoveServer = removeServer,
                                                contentPadding = PaddingValues(
                                                    start = 0.dp,
                                                    top = 0.dp,
                                                    end = 0.dp,
                                                    bottom = 4.dp
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()))
                        }
                    }
                    MainBottomBar(
                        selectedServerName = selectedServerName,
                        pingText = if (pingText == stringResource(R.string.product_tap_for_ping)) {
                            stringResource(R.string.product_ping_unavailable)
                        } else pingText,
                        isRunning = isRunning,
                        isConnecting = connecting,
                        canTestPing = canTestPing,
                        onAction = onAction,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { bottomBarHeightPx = it.height }
                    )
                }
            }
        }
    }
}
