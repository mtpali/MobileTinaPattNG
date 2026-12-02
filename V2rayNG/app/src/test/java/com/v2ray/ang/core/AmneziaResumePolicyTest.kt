package com.v2ray.ang.core

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AmneziaResumePolicyTest {
    @Test
    fun restoresBindingsOnceAfterSixtySecondsEvenWithDuplicateScreenOff() {
        val policy = AmneziaResumePolicy()
        policy.screenOff(1_000L)
        policy.screenOff(30_000L)

        assertTrue(policy.screenOn(61_000L))
        assertFalse(policy.screenOn(62_000L))
    }

    @Test
    fun ignoresShortSleepAndWakeAfterStop() {
        val policy = AmneziaResumePolicy()
        policy.screenOff(1_000L)
        assertFalse(policy.screenOn(60_999L))

        policy.screenOff(70_000L)
        policy.reset()
        assertFalse(policy.screenOn(140_000L))
    }
}
