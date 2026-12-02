package com.v2ray.ang.handler

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ResetStopEvidenceTest {
    @Test
    fun requiresThreeConsecutiveReliableAbsenceSamples() {
        val evidence = ResetStopEvidence()

        assertFalse(evidence.record(false))
        assertFalse(evidence.record(false))
        assertFalse(evidence.record(null))
        assertFalse(evidence.record(false))
        assertFalse(evidence.record(true))
        assertFalse(evidence.record(false))
        assertFalse(evidence.record(false))
        assertTrue(evidence.record(false))
    }
}
