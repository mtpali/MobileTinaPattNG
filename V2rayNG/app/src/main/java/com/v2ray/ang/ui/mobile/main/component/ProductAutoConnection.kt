package com.v2ray.ang.ui.mobile.main.component

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.v2ray.ang.R

@Composable
internal fun ProductAutoConnection(
    isRunning: Boolean,
    isConnecting: Boolean,
    connectingMessage: String?,
    hasFailed: Boolean,
    subscriptionEnded: Boolean,
    selectedServerName: String,
    pingText: String,
    canTestPing: Boolean,
    onToggle: () -> Unit,
    onTestPing: () -> Unit,
    modifier: Modifier = Modifier,
    subscription: @Composable () -> Unit,
) {
    val (artwork, status) = when {
        subscriptionEnded -> R.drawable.red to R.string.product_subscription_expired
        isConnecting -> R.drawable.yellow to R.string.product_connecting
        isRunning -> R.drawable.blue to R.string.product_connected
        hasFailed -> R.drawable.red to R.string.product_connection_failed
        else -> R.drawable.white to R.string.product_disconnected
    }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 18.dp, top = 70.dp, end = 18.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val taps = remember { AutoButtonTaps() }
        AsyncImage(
            model = artwork,
            contentDescription = stringResource(if (isRunning || isConnecting) R.string.acc_stop else R.string.acc_start),
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(226.dp).clip(CircleShape)
                .clickable(role = Role.Button) {
                    if (taps.accept(SystemClock.uptimeMillis())) onToggle()
                },
        )
        Text(
            if (status == R.string.product_connecting && connectingMessage != null) {
                connectingMessage
            } else {
                stringResource(status)
            },
            modifier = Modifier.padding(top = 18.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (isRunning) {
            Text(
                pingText,
                modifier = Modifier.padding(top = 4.dp)
                    .heightIn(min = 48.dp)
                    .clickable(enabled = canTestPing, role = Role.Button, onClick = onTestPing)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
        if (isRunning && selectedServerName.isNotBlank()) {
            Text(
                selectedServerName,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        subscription()
    }
}

/** Local to the visible Auto button. Repeated taps must not cancel a start before its first frame. */
internal class AutoButtonTaps {
    private var acceptedAt: Long? = null

    fun accept(now: Long): Boolean {
        val previous = acceptedAt
        if (previous != null && now - previous < 500L) return false
        acceptedAt = now
        return true
    }
}
