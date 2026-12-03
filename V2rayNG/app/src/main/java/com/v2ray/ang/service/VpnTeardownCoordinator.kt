package com.v2ray.ang.service

import java.util.concurrent.atomic.AtomicBoolean

/** Keeps VPN teardown idempotent and closes TUN before auxiliary/native cleanup. */
internal class VpnTeardownCoordinator {
    private val cleanupClaimed = AtomicBoolean(false)

    fun teardown(
        forceServiceStop: Boolean,
        stopService: () -> Unit,
        closeVpnInterface: () -> Unit,
        publishStoppedState: () -> Unit,
        cleanupAuxiliaries: () -> Unit,
    ) {
        if (forceServiceStop) stopService()
        closeVpnInterface()
        if (!cleanupClaimed.compareAndSet(false, true)) return
        publishStoppedState()
        cleanupAuxiliaries()
    }
}
