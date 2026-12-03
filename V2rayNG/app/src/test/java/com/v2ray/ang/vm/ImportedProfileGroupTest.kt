package com.v2ray.ang.vm

import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ImportedProfileGroupTest {
    @Test fun showsLocalIndexWhenResetRemovedTheSubscriptionRecord() {
        val remote = SubscriptionCache("remote", SubscriptionItem(remarks = "Remote"))
        val groups = subscriptionsWithLocalProfiles(listOf(remote), true, "Imported")
        assertEquals(listOf(AppConfig.DEFAULT_SUBSCRIPTION_ID, remote.guid), groups.map { it.guid })
        assertEquals("Imported", groups.first().subscription.remarks)
    }

    @Test fun hidesEmptyLocalIndexAndDoesNotDuplicateAnExistingRecord() {
        val local = SubscriptionCache(AppConfig.DEFAULT_SUBSCRIPTION_ID, SubscriptionItem(remarks = "Default"))
        assertEquals(emptyList<SubscriptionCache>(), subscriptionsWithLocalProfiles(listOf(local), false, "Imported"))
        assertEquals(1, subscriptionsWithLocalProfiles(listOf(local), true, "Imported").size)
    }
}
