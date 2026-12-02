package com.v2ray.ang.handler

import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.isSubscriptionRetirementMarker
import com.v2ray.ang.enums.EConfigType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SubscriptionRetirementMarkerTest {
    @Test
    fun matchesOnlyTheReservedUnauthenticatedSocksEndpoint() {
        val marker = ProfileItem.create(EConfigType.SOCKS).apply {
            server = "1"
            serverPort = "1"
        }
        assertTrue(marker.isSubscriptionRetirementMarker())
        assertFalse(marker.copy(configType = EConfigType.HTTP).isSubscriptionRetirementMarker())
        assertFalse(marker.copy(serverPort = "1080").isSubscriptionRetirementMarker())
        assertFalse(marker.copy(username = "user").isSubscriptionRetirementMarker())
        assertFalse(marker.copy(password = "pass").isSubscriptionRetirementMarker())
        assertFalse(marker.copy(server = "example.com").isSubscriptionRetirementMarker())
    }
}
