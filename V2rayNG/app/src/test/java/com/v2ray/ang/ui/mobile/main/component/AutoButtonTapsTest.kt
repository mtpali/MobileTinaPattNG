package com.v2ray.ang.ui.mobile.main.component

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutoButtonTapsTest {
    @Test
    fun firstTapStartsAndBurstDoesNotPostponeDeliberateCancel() {
        val taps = AutoButtonTaps()
        assertTrue(taps.accept(0L))
        assertFalse(taps.accept(120L))
        assertFalse(taps.accept(499L))
        assertTrue(taps.accept(500L))
        assertFalse(taps.accept(510L))
        assertTrue(taps.accept(1500L))
    }
}
