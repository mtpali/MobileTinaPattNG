package com.v2ray.ang.vm

import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SubscriptionTabsTest {
    @Test fun numberingIsOnlyForImportedTabsAndRestartsWithTheCurrentList() {
        val usage = SubscriptionUsageInfo(total = 100, download = 12, expire = 2000000000)
        val first = SubscriptionCache("a", SubscriptionItem(remarks = "import sub", url = "https://one.example", usageInfo = usage))
        val second = SubscriptionCache("b", SubscriptionItem(remarks = "brand", url = "https://two.example"))
        val local = SubscriptionCache("local", SubscriptionItem(remarks = "brand"))
        fun tabs(vararg entries: SubscriptionCache) = subscriptionTabs(entries.toList(), { it == "brand" }, { "#$it" }, { "brand" })
        val groups = tabs(local, first, second)
        assertEquals(listOf("brand", "#1", "#2"), groups.map { it.remarks })
        assertEquals(usage, groups[1].usageInfo)
        assertEquals("import sub", first.subscription.remarks)
        assertEquals(0, tabs().size)
        assertEquals("#1", tabs(second).single().remarks)
    }
}
