package com.v2ray.ang.handler

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.dto.entities.ProfileItem

/** Every user export/editor/deletion entry rechecks persisted ownership. */
internal object ProfileActionPolicy {
    fun restricted(value: String): Boolean {
        val source = value.trim().trimStart('\uFEFF').trimStart()
        return source.isNotEmpty() && (source.startsWith("https://raw.githubusercontent.com/", ignoreCase = true) || source.first().code == 35)
    }

    fun seal(item: SubscriptionItem, previous: SubscriptionItem? = null) {
        item.actionRestricted = item.actionRestricted || (previous != null && !allows(previous)) || restricted(item.url) || restricted(item.remarks)
    }

    fun allows(item: SubscriptionItem): Boolean =
        !item.actionRestricted && !restricted(item.url) && !restricted(item.remarks)

    fun allowsSubscription(id: String): Boolean = when {
        else -> MmkvManager.decodeSubscription(id.ifBlank { AppConfig.DEFAULT_SUBSCRIPTION_ID })?.let(::allows)
            ?: (id.isBlank() || id == AppConfig.DEFAULT_SUBSCRIPTION_ID)
    }

    fun allowsProfile(guid: String): Boolean {
        val profile = MmkvManager.decodeServerConfig(guid) ?: return false
        return !restricted(profile.remarks) && allowsSubscription(profile.subscriptionId)
    }
}
