package com.v2ray.ang.ui.mobile.main

internal object SmartConnectPolicy {
    fun bestServer(delays: Iterable<Pair<String, Long>>): String? =
        delays.asSequence()
            .filter { (_, delay) -> delay > 0L }
            .minByOrNull { (_, delay) -> delay }
            ?.first
}
