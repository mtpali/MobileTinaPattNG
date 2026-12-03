package com.v2ray.ang.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SmartConnectHandoffTest {
    @Test
    fun onlyTheOwningAttemptCanConsumeTheSelectionOnce() {
        val handoff = SmartConnectHandoff()
        handoff.begin("current")
        assertFalse(handoff.offer("previous", "wrong-profile"))
        assertTrue(handoff.offer("current", "selected-profile"))

        assertNull(handoff.take("previous"))
        assertEquals("selected-profile", handoff.take("current"))
        assertNull(handoff.take("current"))
    }

    @Test
    fun cancellingAnAttemptInvalidatesItsQueuedStart() {
        val handoff = SmartConnectHandoff()
        handoff.begin("previous")
        assertTrue(handoff.offer("previous", "old-profile"))
        handoff.clear()
        assertFalse(handoff.isPending)
        handoff.begin("current")

        assertNull(handoff.take("previous"))
        assertNull(handoff.take("current"))
    }
}
