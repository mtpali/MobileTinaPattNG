package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

class CustomSubscriptionExpiryTest {
    @Test
    fun offsetAndTehranLocalTimestampsResolveToTheSameInstant() {
        val expected = Instant.parse("2026-12-24T11:30:00Z").epochSecond
        assertEquals(expected, parseComment("2026-12-24T15:00:00+03:30")?.epochSeconds)
        assertEquals(expected, parseComment("2026-12-24T15:00:00")?.epochSeconds)
    }

    @Test
    fun onlyACompleteConfigWithoutCommentRenewsExpiry() {
        val renewed = CustomSubscriptionExpiry.parse("""{"inbounds":[],"outbounds":[],"routing":{}}""")
        assertNotNull(renewed)
        assertNull(renewed?.epochSeconds)
        assertNull(CustomSubscriptionExpiry.parse("""{"outbounds":[]}"""))
        assertNull(parseComment("unreadable"))
    }

    @Test
    fun displayKeepsLegacyUsageAndPrioritizesExplicitCustomExpiry() {
        val legacy = SubscriptionItem(trafficUploadBytes = 9, trafficDownloadBytes = 16, expireEpochSeconds = 90)
        assertEquals(25L, legacy.usageInfoForDisplay()?.used)
        assertEquals(90L, legacy.usageInfoForDisplay()?.expire)
        legacy.usageInfo = SubscriptionUsageInfo(expire = 70, supportUrl = "https://example.com")
        legacy.commentExpireEpochSeconds = 50
        assertEquals(50L, legacy.usageInfoForDisplay()?.expire)
        assertEquals("https://example.com", legacy.usageInfoForDisplay()?.supportUrl)
    }

    private fun parseComment(comment: String) =
        CustomSubscriptionExpiry.parse("""{"inbounds":[],"outbounds":[],"routing":{},"_comment":"$comment"}""")
}
