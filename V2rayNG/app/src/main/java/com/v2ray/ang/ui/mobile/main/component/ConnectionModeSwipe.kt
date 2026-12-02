package com.v2ray.ang.ui.mobile.main.component

import kotlin.math.abs

internal fun modeAfterSwipe(manualMode: Boolean, dx: Float, dy: Float, threshold: Float): Boolean? {
    if (abs(dx) < threshold || abs(dx) <= 1.2f * abs(dy)) return null
    val toManual = dx > 0f
    return toManual.takeIf { it != manualMode }
}
