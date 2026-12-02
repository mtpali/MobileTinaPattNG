package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R

private val autoButtonSize = 238.dp

@Composable
internal fun ProductAutoConnection(
    isRunning: Boolean,
    isConnecting: Boolean,
    hasFailed: Boolean,
    displayText: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artwork = when {
        isConnecting -> R.drawable.yellow
        isRunning -> R.drawable.blue
        hasFailed -> R.drawable.red
        else -> R.drawable.white
    }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(artwork),
            contentDescription = stringResource(if (isRunning || isConnecting) R.string.acc_stop else R.string.acc_start),
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(autoButtonSize)
                .clickable(role = Role.Button, onClick = onToggle),
        )
        Text(displayText, style = MaterialTheme.typography.bodyMedium)
    }
}
