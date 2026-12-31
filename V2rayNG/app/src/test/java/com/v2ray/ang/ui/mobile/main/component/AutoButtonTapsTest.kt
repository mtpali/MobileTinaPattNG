package com.v2ray.ang.ui.mobile.main.component

import com.v2ray.ang.ui.mobile.main.AutoButtonTaps
import com.v2ray.ang.ui.mobile.main.AutoButtonTaps.Action
import com.v2ray.ang.ui.mobile.main.AutoStop
import com.v2ray.ang.ui.mobile.main.AutoStopWait
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutoButtonTapsTest {
    @Test
    fun firstTapStartsAndBurstDoesNotPostponeDeliberateCancel() {
        val taps = AutoButtonTaps()
        assertEquals(Action.TOGGLE, taps.tap(0, false, AutoStop.IDLE))
        assertEquals(Action.IGNORE, taps.tap(120, false, AutoStop.IDLE))
        assertEquals(Action.IGNORE, taps.tap(499, false, AutoStop.IDLE))
        assertEquals(Action.TOGGLE, taps.tap(500, false, AutoStop.IDLE))
        assertEquals(Action.IGNORE, taps.tap(510, false, AutoStop.IDLE))
    }

    @Test
    fun reconnectAcceptedImmediatelyBeforeOrAfterStopEventAndCleanup() {
        for (running in listOf(true, false)) {
            val taps = AutoButtonTaps()
            assertEquals(Action.STOP, taps.tap(1000, true, AutoStop.IDLE))
            assertEquals(Action.QUEUE, taps.tap(1001, running, AutoStop.STOPPING))
            assertEquals(Action.IGNORE, taps.tap(1010, running, AutoStop.RECONNECT))
            assertEquals(Action.UNQUEUE, taps.tap(1501, running, AutoStop.RECONNECT))
        }
        val fast = AutoButtonTaps()
        assertEquals(Action.STOP, fast.tap(0, true, AutoStop.IDLE))
        assertEquals(Action.TOGGLE, fast.tap(1, false, AutoStop.IDLE))
        assertEquals(Action.IGNORE, fast.tap(2, false, AutoStop.IDLE))
    }

    @Test
    fun staleQueryDoesNotReleaseStopAndNativeCleanupIsRequired() = runTest {
        val wait = AutoStopWait()
        val cleanup = CompletableDeferred<Unit>()
        var stops = 0
        val ready = async(start = CoroutineStart.UNDISPATCHED) {
            wait.run({ stops++; wait.notRunning() }, { error("unexpected query") }) { cleanup.await() }
        }
        assertFalse(ready.isCompleted)
        wait.stopped()
        wait.stopped()
        testScheduler.runCurrent()
        assertFalse(ready.isCompleted)
        cleanup.complete(Unit)
        assertTrue(ready.await())
        assertEquals(1, stops)
    }

    @Test
    fun deadDaemonQueryTimeoutAndCancellationCannotLeakIntoNextStop() = runTest {
        val wait = AutoStopWait()
        var queries = 0
        assertTrue(wait.run({}, { queries++; wait.notRunning() }) { error("no daemon") })
        assertEquals(1, queries)
        assertFalse(wait.run({}, {}) {})
        val cancelled = async(start = CoroutineStart.UNDISPATCHED) { wait.run({}, {}) {} }
        cancelled.cancelAndJoin()
        wait.stopped()
        assertFalse(wait.run({ wait.stopped() }, {}) { CompletableDeferred<Unit>().await() })
        assertTrue(wait.run({ wait.stopped() }, {}) {})
    }
}
