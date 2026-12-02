package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.main.MainAction

@Composable
fun MainBottomBar(
    selectedServerName: String,
    pingText: String,
    isRunning: Boolean,
    isConnecting: Boolean,
    canTestPing: Boolean,
    onAction: (MainAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pingDescription = stringResource(R.string.product_tap_for_ping)
    val dockText = colorResource(R.color.mobiletina_manual_dock_text)
    // The first 28 dp reserve the touch target that projects above the dock.
    Box(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).height(182.dp)) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(154.dp)
                .background(colorResource(R.color.mobiletina_manual_dock_bg))
                .then(
                    if (isRunning && canTestPing) {
                        Modifier.clickable(role = Role.Button) { onAction(MainAction.TestCurrentServer) }
                            .semantics { contentDescription = pingDescription }
                    } else {
                        Modifier
                    }
                )
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Image(
            painter = painterResource(if (isRunning) R.drawable.fab else R.drawable.stop),
            contentDescription = stringResource(if (isRunning || isConnecting) R.string.acc_stop else R.string.acc_start),
            contentScale = ContentScale.Fit,
            modifier = Modifier.align(Alignment.TopCenter).size(92.dp).clip(CircleShape)
                .clickable(role = Role.Button) { onAction(MainAction.ToggleService) },
        )
        Image(
            painter = painterResource(R.drawable.auto),
            contentDescription = stringResource(R.string.action_smart_connect),
            contentScale = ContentScale.Fit,
            modifier = Modifier.align(Alignment.TopCenter).offset(y = 92.dp).size(145.dp, 52.dp)
                .clickable(role = Role.Button) { onAction(MainAction.SmartConnect) },
        )
        if (selectedServerName.isNotBlank()) {
            Row(
                modifier = Modifier.align(Alignment.TopCenter).offset(y = 148.dp)
                    .height(28.dp)
                    .clickable(enabled = canTestPing, role = Role.Button) { onAction(MainAction.TestCurrentServer) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selectedServerName,
                    modifier = Modifier.widthIn(max = 230.dp).weight(1f, fill = false),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = dockText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("•", modifier = Modifier.padding(horizontal = 7.dp), color = dockText)
                Text(pingText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = dockText)
            }
        }
    }
}
