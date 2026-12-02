package com.v2ray.ang.ui.mobile.main.component

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ConnectionModeSwipeTest {
    @Test fun swipesFollowTheLegacyDirections() {
        assertEquals(true, modeAfterSwipe(false, 55f, 4f, 42f))
        assertEquals(false, modeAfterSwipe(true, -55f, 4f, 42f))
    }

    @Test fun pullToRefreshAndShortDragsDoNotSwitchModes() {
        assertNull(modeAfterSwipe(true, -50f, 80f, 42f))
        assertNull(modeAfterSwipe(false, 41f, 0f, 42f))
        assertNull(modeAfterSwipe(true, 78f, 0f, 42f))
    }
}
