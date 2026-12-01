package com.v2ray.ang.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MobileTinaSessionLimiterTest {
    @Test
    fun sessionDeadlineUsesElapsedRealtimeAndExactlyTwentyFourHours() {
        assertEquals(86_400_000L, SessionLimitPolicy.MAX_SESSION_MILLIS)
        assertEquals(90_000_000L, SessionLimitPolicy.triggerAt(3_600_000L))
    }

    @Test
    fun exactAlarmIsUsedOnlyWhenThePlatformAllowsIt() {
        assertTrue(SessionLimitPolicy.useExactAlarm(29, false))
        assertTrue(SessionLimitPolicy.useExactAlarm(30, false))
        assertFalse(SessionLimitPolicy.useExactAlarm(31, false))
        assertTrue(SessionLimitPolicy.useExactAlarm(31, true))
    }
}
