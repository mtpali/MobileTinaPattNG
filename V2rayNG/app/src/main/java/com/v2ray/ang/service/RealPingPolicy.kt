package com.v2ray.ang.service

/** Keep real probes independent of direct TCP reachability and bound older-device resource use. */
internal object RealPingPolicy {
    fun concurrency(requested: Int, lowRam: Boolean, sdk: Int): Int =
        requested.coerceIn(1, if (lowRam || sdk <= 28) 4 else 32)

    fun autoWorkers(requested: Int, count: Int): Int = minOf(requested, 8, count)

    fun measureWithFallback(
        primary: String,
        secondary: String,
        checkActive: () -> Unit,
        measure: (String) -> Long,
    ): Long {
        checkActive()
        val first = measure(primary)
        if (first >= 0L || primary == secondary) return first
        checkActive()
        return measure(secondary)
    }
}
