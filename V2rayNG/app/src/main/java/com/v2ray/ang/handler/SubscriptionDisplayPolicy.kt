package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.SubscriptionUsageInfo

private const val MILLIS_PER_SECOND = 1000L
private const val MILLIS_PER_DAY = 86_400_000L

internal enum class SubscriptionValidityLabel { EXPIRED, TRAFFIC_EXHAUSTED, REMAINING, HIDDEN }

/** Locale-neutral values the subscription information box renders. */
internal data class SubscriptionInfoUiModel(
    val title: String?,
    val usedBytes: Long,
    /** Traffic quota in bytes; 0 means unlimited. */
    val totalBytes: Long,
    /** Used share of the quota in 0..1; null when the quota is unlimited. */
    val trafficFraction: Float?,
    val trafficExhausted: Boolean,
    /** Expiry in epoch milliseconds; null when the subscription never expires. */
    val expireMillis: Long?,
    val expired: Boolean,
    val remainingDays: Long?,
    /** One UI wake-up at the next displayed-day boundary, or none after expiry. */
    val nextRefreshDelayMillis: Long?,
    val supportUrl: String?,
    val webPageUrl: String?,
) {
    val validityLabel: SubscriptionValidityLabel get() = when {
        expired -> SubscriptionValidityLabel.EXPIRED
        trafficExhausted -> SubscriptionValidityLabel.TRAFFIC_EXHAUSTED
        expireMillis != null -> SubscriptionValidityLabel.REMAINING
        else -> SubscriptionValidityLabel.HIDDEN
    }

    val trafficLow: Boolean get() = trafficFraction != null && trafficFraction >= TRAFFIC_WARNING_FRACTION

    companion object {
        const val TRAFFIC_WARNING_FRACTION = 0.9f
    }
}

internal fun buildSubscriptionInfoUiModel(
    info: SubscriptionUsageInfo,
    nowMillis: Long,
): SubscriptionInfoUiModel {
    val unlimited = info.total <= 0L
    val expireMillis = info.expire.takeIf { it > 0L }
        ?.coerceAtMost(Long.MAX_VALUE / MILLIS_PER_SECOND)?.let { it * MILLIS_PER_SECOND }
    val remainingMillis = expireMillis?.let { (it - nowMillis).coerceAtLeast(0L) }
    return SubscriptionInfoUiModel(
        title = info.title,
        usedBytes = info.used,
        totalBytes = if (unlimited) 0L else info.total,
        trafficFraction = if (unlimited) null else (info.used.toDouble() / info.total).toFloat().coerceIn(0f, 1f),
        trafficExhausted = info.trafficExhausted,
        expireMillis = expireMillis,
        expired = remainingMillis == 0L,
        remainingDays = remainingMillis?.let { if (it == 0L) 0L else 1L + (it - 1L) / MILLIS_PER_DAY },
        nextRefreshDelayMillis = remainingMillis?.takeIf { it > 0L }?.let {
            if (info.trafficExhausted) it else 1L + (it - 1L) % MILLIS_PER_DAY
        },
        supportUrl = info.supportUrl,
        webPageUrl = info.webPageUrl,
    )
}

