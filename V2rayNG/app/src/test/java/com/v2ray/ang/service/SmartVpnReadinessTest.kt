package com.v2ray.ang.service

import com.v2ray.ang.contracts.Tun2SocksControl
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SmartVpnReadinessTest {

    @Test
    fun builtInXrayTunConfirmsAutoStartWithoutAnExternalTunnel() {
        assertTrue(smartVpnReady(coreAndInterfaceRunning = true, tunnel = null))
        assertFalse(smartVpnReady(coreAndInterfaceRunning = false, tunnel = null))
    }

    @Test
    fun externalHevTunMustBeRunningBeforeAutoStartIsConfirmed() {
        assertFalse(smartVpnReady(coreAndInterfaceRunning = true, tunnel = hev(running = false)))
        assertTrue(smartVpnReady(coreAndInterfaceRunning = true, tunnel = hev(running = true)))
        assertFalse(smartVpnReady(coreAndInterfaceRunning = false, tunnel = hev(running = true)))
    }

    private fun hev(running: Boolean): Tun2SocksControl = object : Tun2SocksControl {
        override fun startTun2Socks() = true
        override fun stopTun2Socks() = Unit
        override fun isTun2SocksRunning() = running
    }
}
