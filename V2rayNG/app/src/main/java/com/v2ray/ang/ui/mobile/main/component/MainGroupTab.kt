package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.flow.StateFlow

private val SELECTED_TAB_MARGIN = 12.dp

@Composable
fun GroupTabBar(
    groups: List<GroupMapItem>,
    selectedTabIndex: Int,
    mainViewModel: MainViewModel,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onTabLongPress: ((String) -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            groups.forEachIndexed { index, group ->
                key(group.id) {
                    val serverFlow = remember(group.id, mainViewModel) { mainViewModel.serversForGroup(group.id) }
                    GroupTabItem(
                        group = group,
                        selected = index == selectedTabIndex,
                        serverFlow = serverFlow,
                        onClick = { onTabClick(index) },
                        onHold = onTabLongPress,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupTabItem(
    group: GroupMapItem,
    selected: Boolean,
    serverFlow: StateFlow<List<ServersCache>>,
    onClick: () -> Unit,
    onHold: ((String) -> Unit)?,
) {
    val servers by serverFlow.collectAsStateWithLifecycle()
    // The default group (empty id) never showed a count.
    val count = if (group.id.isEmpty()) 0 else servers.size
    val colors = MaterialTheme.colorScheme
    val bringIntoView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(LocalDensity.current) { SELECTED_TAB_MARGIN.toPx() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val onCurrentHold by rememberUpdatedState(onHold)
    val holdGesture = if (selected && onHold != null && lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        group.id.isNotBlank() && group.id != AppConfig.DEFAULT_SUBSCRIPTION_ID
    ) {
        Modifier.pointerInput(group.id) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val interrupted = withTimeoutOrNull(2_000L) {
                    var holding = true
                    while (holding) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val finger = event.changes.singleOrNull { it.id == down.id }
                        holding = finger != null && finger.pressed &&
                            (finger.position - down.position).getDistance() <= touchSlop &&
                            event.changes.count { it.pressed } == 1
                    }
                    true
                }
                if (interrupted == null && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    onCurrentHold?.invoke(group.id)
                    // Consume release only after a hold. Ordinary taps and horizontal scroll remain selectable.
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            }
        }
    } else Modifier

    // Bring the tab in with some room around it so the pill never ends up flush against the bar's
    // rounded edge; at the first and last tab the scroll stops at the bar's own inner padding.
    LaunchedEffect(selected, size) {
        if (selected && size != IntSize.Zero) {
            bringIntoView.bringIntoView(
                Rect(-marginPx, 0f, size.width + marginPx, size.height.toFloat())
            )
        }
    }

    Box(
        modifier = Modifier
            .bringIntoViewRequester(bringIntoView)
            .onSizeChanged { size = it }
            .height(48.dp)
            .then(holdGesture)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
    ) {
        Text(
            text = group.remarks + if (count > 0) " ($count)" else "",
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Box(Modifier.align(Alignment.BottomCenter).matchParentSize()) {
                HorizontalDivider(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    thickness = 3.dp,
                    color = colors.secondary,
                )
            }
        }
    }
}
