package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.SubscriptionInfoUiModel
import com.v2ray.ang.handler.SubscriptionValidityLabel
import com.v2ray.ang.handler.buildSubscriptionInfoUiModel
import kotlinx.coroutines.delay

@Composable
internal fun SubscriptionInfoCard(info: SubscriptionUsageInfo, modifier: Modifier = Modifier) {
    val model by rememberSubscriptionCardModel(info)
    val stats = model ?: return
    val total = if (stats.totalBytes > 0L) {
        stats.totalBytes.toTrafficString()
    } else {
        stringResource(R.string.sub_info_unlimited)
    }
    val days = when (stats.validityLabel) {
        SubscriptionValidityLabel.EXPIRED -> stringResource(R.string.mobiletina_subscription_expired)
        SubscriptionValidityLabel.TRAFFIC_EXHAUSTED -> stringResource(R.string.mobiletina_subscription_traffic_exhausted)
        else -> stats.remainingDays?.let { stringResource(R.string.product_subscription_days_remaining, it) }.orEmpty()
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colorResource(R.color.mobiletina_subscription_card),
        border = BorderStroke(1.dp, colorResource(R.color.mobiletina_subscription_stroke)),
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.padding(start = 18.dp, top = 15.dp, end = 18.dp, bottom = 14.dp)) {
            Text(
                text = stringResource(R.string.product_subscription_title),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            stats.trafficFraction?.let { fraction ->
                Spacer(Modifier.height(13.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = colorResource(R.color.mobiletina_subscription_progress_indicator),
                    trackColor = colorResource(R.color.mobiletina_subscription_progress_track),
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    days,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Rtl),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.sub_info_traffic, stats.usedBytes.toTrafficString(), total),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
internal fun rememberSubscriptionCardModel(info: SubscriptionUsageInfo?): State<SubscriptionInfoUiModel?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(
        initialValue = info?.let { buildSubscriptionInfoUiModel(it, System.currentTimeMillis()) },
        key1 = info,
        key2 = lifecycle,
    ) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val current = info?.let { buildSubscriptionInfoUiModel(it, System.currentTimeMillis()) }
                value = current
                val next = current?.nextRefreshDelayMillis ?: break
                delay(next)
            }
        }
    }
}
