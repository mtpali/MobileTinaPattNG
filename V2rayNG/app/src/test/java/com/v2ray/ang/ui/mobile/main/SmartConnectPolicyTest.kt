package com.v2ray.ang.ui.mobile.main

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SmartConnectPolicyTest {
    @Test
    fun selectsTheFastestPositiveDelay() {
        assertEquals("fast", SmartConnectPolicy.bestServer(
            listOf("slow" to 420L, "fast" to 35L, "failed" to -1L, "untested" to 0L)
        ))
    }

    @Test
    fun returnsNullWhenNoServerHasASuccessfulDelay() {
        assertNull(SmartConnectPolicy.bestServer(listOf("failed" to -1L, "untested" to 0L)))
    }
}
