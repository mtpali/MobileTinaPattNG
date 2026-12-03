package com.v2ray.ang.dto.entities

data class SubscriptionItem(
    var remarks: String = "",
    var url: String = "",
    var enabled: Boolean = true,
    val addedTime: Long = System.currentTimeMillis(),
    var lastUpdated: Long = -1,
    var autoUpdate: Boolean = false,
    var updateInterval: Long = 1440, // in minutes, default to 24 hours
    var prevProfile: String? = null,
    var nextProfile: String? = null,
    var filter: String? = null,
    var allowInsecureUrl: Boolean = false,
    var userAgent: String? = null,
    var requestHeaders: String? = null,
    var overrideAddress: String? = null,
    var overridePort: Int? = null,
    var usageInfo: SubscriptionUsageInfo? = null,
    var actionRestricted: Boolean = false,
    var trafficUploadBytes: Long? = null,
    var trafficDownloadBytes: Long? = null,
    var trafficTotalBytes: Long? = null,
    var expireEpochSeconds: Long? = null,
    var commentExpireEpochSeconds: Long? = null,
) {
    fun usageInfoForDisplay(): SubscriptionUsageInfo? {
        val legacyUsage = if (trafficUploadBytes != null || trafficDownloadBytes != null ||
            trafficTotalBytes != null || expireEpochSeconds != null
        ) {
            SubscriptionUsageInfo(
                upload = trafficUploadBytes ?: 0L,
                download = trafficDownloadBytes ?: 0L,
                total = trafficTotalBytes ?: 0L,
                expire = expireEpochSeconds ?: 0L,
            )
        } else null
        val latestUsage = usageInfo ?: legacyUsage
        val customExpiry = commentExpireEpochSeconds?.takeIf { it > 0L } ?: return latestUsage
        return (latestUsage ?: SubscriptionUsageInfo()).copy(expire = customExpiry)
    }
}

