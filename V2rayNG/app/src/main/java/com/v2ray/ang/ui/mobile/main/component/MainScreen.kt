package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.util.Utils
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.extension.toastError
import com.v2ray.ang.vm.MainViewModel
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainStatus
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val displayText = mainViewModel.formatStatus(uiState.status)
    val connecting = uiState.smartConnecting || uiState.status is MainStatus.Connecting
    val selectedGuid = uiState.selectedGuid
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

    val isDarkTheme = LocalDarkTheme.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var manualMode by rememberSaveable { mutableStateOf(false) }
    val searchQuery = uiState.searchQuery
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }
    var showDonate by rememberSaveable { mutableStateOf(false) }
    var showUpdateSubDialog by remember { mutableStateOf(false) }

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
        showDonate = showDonate,
        onDismissDonate = { showDonate = false },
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
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }

    if (showUpdateSubDialog) {
        SubscriptionUpdateDialog(
            subId = uiState.selectedGroupId,
            onLoadingStateChanged = { loading -> mainViewModel.setLoading(loading) },
            onUpdated = { onAction(MainAction.RefreshGroups) },
            onDismiss = { showUpdateSubDialog = false }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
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
                    isLoading = isLoading,
                    showSearch = showSearch,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { onAction(MainAction.Search(it)) },
                    onSearchClose = {
                        onAction(MainAction.Search(""))
                        showSearch = false
                    },
                    onSearchToggle = { show: Boolean -> showSearch = show },
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onDonateClick = { showDonate = true },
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
                            MainMoreMenuAction.UpdateSubscriptions -> showUpdateSubDialog = true
                        }
                    }
                )
            },
            floatingActionButton = {},
        ) { innerPadding ->
            val layoutDirection = LocalLayoutDirection.current
            val bottomBarHeight = with(LocalDensity.current) { bottomBarHeightPx.toDp() }

            Column(Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding())) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = { manualMode = !manualMode }) {
                        Text(stringResource(if (manualMode) R.string.product_auto_mode else R.string.product_manual_mode))
                    }
                }
                if (!manualMode) {
                    val selectedGroup = groups.firstOrNull { it.id == uiState.selectedGroupId }
                    if (groups.size > 1) {
                        GroupTabBar(
                            groups = groups,
                            selectedTabIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }.coerceAtLeast(0),
                            mainViewModel = mainViewModel,
                            onTabClick = { index ->
                                val groupId = groups[index].id
                                if (groupId != uiState.selectedGroupId) onAction(MainAction.SelectGroup(groupId))
                            },
                        )
                    }
                    selectedGroup?.usageInfo?.let { info ->
                        SubscriptionInfoCard(
                            info = info,
                            fallbackTitle = selectedGroup.remarks,
                            onOpenLink = { Utils.openUri(context, it) },
                            onRefresh = { onAction(MainAction.UpdateGroupSubscription(selectedGroup.id)) },
                        )
                    }
                    ProductAutoConnection(
                        isRunning = isRunning,
                        isConnecting = connecting,
                        hasFailed = uiState.connectionFailed,
                        displayText = if (uiState.smartConnecting) stringResource(R.string.action_smart_connect) else displayText,
                        onToggle = { onAction(MainAction.SmartConnect) },
                        modifier = Modifier.weight(1f).padding(bottom = innerPadding.calculateBottomPadding()),
                    )
                } else Box(Modifier.weight(1f)) {
                    if (groups.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                // No bottom padding: the lists run behind the floating connection bar.
                                .padding(
                                    start = innerPadding.calculateStartPadding(layoutDirection),
                                    end = innerPadding.calculateEndPadding(layoutDirection)
                                )
                        ) {
                            if (groups.size > 1) {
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
                                    if (group.id.isNotEmpty()) group.usageInfo?.let { info ->
                                        SubscriptionInfoCard(
                                            info = info,
                                            fallbackTitle = group.remarks,
                                            onOpenLink = { Utils.openUri(context, it) },
                                            onRefresh = { onAction(MainAction.UpdateGroupSubscription(group.id)) },
                                        )
                                    }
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
                                                bottom = bottomBarHeight + 8.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    MainBottomBar(
                        displayText = displayText,
                        isRunning = isRunning,
                        isDarkTheme = isDarkTheme,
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
