package com.v2ray.ang.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class VpnTeardownCoordinatorTest {
    @Test
    fun forcedStopClosesTunBeforePublishingAndAuxiliaryCleanup() {
        val events = mutableListOf<String>()
        VpnTeardownCoordinator().teardown(
            forceServiceStop = true,
            stopService = { events += "stop-service" },
            closeVpnInterface = { events += "close-interface" },
            publishStoppedState = { events += "publish-stopped" },
            cleanupAuxiliaries = { events += "cleanup" },
        )
        assertEquals(listOf("stop-service", "close-interface", "publish-stopped", "cleanup"), events)
    }

    @Test
    fun repeatedTeardownClosesAgainButPublishesAndCleansOnlyOnce() {
        val events = mutableListOf<String>()
        val coordinator = VpnTeardownCoordinator()
        val teardown = {
            coordinator.teardown(
                forceServiceStop = false,
                stopService = { events += "stop-service" },
                closeVpnInterface = { events += "close-interface" },
                publishStoppedState = { events += "publish-stopped" },
                cleanupAuxiliaries = { events += "cleanup" },
            )
        }
        teardown()
        teardown()
        assertEquals(
            listOf("close-interface", "publish-stopped", "cleanup", "close-interface"),
            events,
        )
    }
}
