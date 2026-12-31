package com.v2ray.ang.service

import kotlinx.coroutines.CancellationException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class RealPingPolicyTest {
    @Test fun failedPrimaryUsesSecondary() {
        val calls = mutableListOf<String>()
        val result = RealPingPolicy.measureWithFallback("first", "second", {}) {
            calls += it
            if (it == "first") -1L else 82L
        }
        assertEquals(82L, result)
        assertEquals(listOf("first", "second"), calls)
    }

    @Test fun successAndIdenticalUrlsDoNotRetry() {
        var calls = 0
        assertEquals(0L, RealPingPolicy.measureWithFallback("a", "b", {}) { calls++; 0L })
        assertEquals(-1L, RealPingPolicy.measureWithFallback("a", "a", {}) { calls++; -1L })
        assertEquals(2, calls)
    }

    @Test fun cancellationPreventsRetry() {
        var checks = 0
        var calls = 0
        assertThrows(CancellationException::class.java) {
            RealPingPolicy.measureWithFallback("a", "b", { if (++checks == 2) throw CancellationException() }) {
                calls++
                -1L
            }
        }
        assertEquals(1, calls)
    }

    @Test fun autoDoesNotAllocateOneWorkerPerProfile() {
        assertEquals(4, RealPingPolicy.autoWorkers(RealPingPolicy.concurrency(32, true, 33), 10000))
        assertEquals(8, RealPingPolicy.autoWorkers(32, 10000))
        assertEquals(2, RealPingPolicy.autoWorkers(8, 2))
        assertEquals(0, RealPingPolicy.autoWorkers(8, 0))
    }

    @Test fun olderAndLowRamDevicesHaveBoundedConcurrency() {
        assertEquals(4, RealPingPolicy.concurrency(128, false, 26))
        assertEquals(4, RealPingPolicy.concurrency(128, true, 37))
        assertEquals(32, RealPingPolicy.concurrency(128, false, 37))
        assertEquals(1, RealPingPolicy.concurrency(0, true, 26))
    }
}
