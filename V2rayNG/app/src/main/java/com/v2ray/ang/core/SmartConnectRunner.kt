package com.v2ray.ang.core

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** The same selection/start policy for Auto and the widget, owned by the core service. */
internal class SmartConnectRunner(private val runtime: Runtime) {
    interface Runtime {
        suspend fun servers(): List<String>
        fun startProbe(batchId: Long, servers: List<String>, retry: Boolean)
        fun probeStarted(batchId: Long): Boolean
        fun probeEnded(): Boolean
        // Read only on the main dispatcher, before the next suspension or cancellation.
        fun results(): Map<String, Long>
        fun cancelProbe()
        suspend fun startSelected(guid: String)
        fun isRunning(): Boolean
        fun now(): Long
        suspend fun pause(millis: Long)
    }

    enum class Result { CONNECTED, NO_SERVERS, NO_WORKING_SERVER, START_TIMEOUT }

    suspend fun run(firstBatchId: Long): Result {
        val servers = runtime.servers().distinct()
        currentCoroutineContext().ensureActive()
        if (servers.isEmpty()) return Result.NO_SERVERS
        val selected = if (servers.size == 1) servers.single() else {
            probe(firstBatchId, servers, retry = false) ?: run {
                runtime.pause(RETRY_DELAY_MS)
                // A few stalled peers can occupy every low-memory worker. Give the tail a turn.
                probe(firstBatchId + 1L, servers.reversed(), retry = true)
            }
        } ?: return Result.NO_WORKING_SERVER

        currentCoroutineContext().ensureActive()
        runtime.startSelected(selected)
        val deadline = runtime.now() + START_CONFIRM_TIMEOUT_MS
        while (runtime.now() < deadline) {
            currentCoroutineContext().ensureActive()
            if (runtime.isRunning()) return Result.CONNECTED
            runtime.pause(RESULT_POLL_MS)
        }
        return if (runtime.isRunning()) Result.CONNECTED else Result.START_TIMEOUT
    }

    private suspend fun probe(batchId: Long, servers: List<String>, retry: Boolean): String? {
        currentCoroutineContext().ensureActive()
        val candidates = servers.toHashSet()
        try {
            runtime.startProbe(batchId, servers, retry)
            val ackDeadline = runtime.now() + ACK_TIMEOUT_MS
            while (!runtime.probeStarted(batchId)) {
                currentCoroutineContext().ensureActive()
                if (runtime.probeEnded() || runtime.now() >= ackDeadline) return null
                runtime.pause(RESULT_POLL_MS)
            }

            // Android cold start must not consume Xray's 12 s network timeout or Aether's budget.
            val deadline = runtime.now() + maxOf(XRAY_DELAY_MS, AetherDelayTester.TEST_BUDGET_MS) + DELIVERY_MARGIN_MS
            var settleUntil = deadline
            while (true) {
                currentCoroutineContext().ensureActive()
                // A pending zero can turn positive without changing the map size. Iterate only
                // delivered entries and recompute the winner without copying the result map.
                var best: String? = null
                var lowest = Long.MAX_VALUE
                var completed = 0
                for ((guid, delay) in runtime.results()) {
                    if (guid !in candidates || delay == 0L) continue
                    completed++
                    if (delay > 0L && delay < lowest) {
                        lowest = delay
                        best = guid
                    }
                }
                val now = runtime.now()
                settleUntil = if (best == null) deadline else minOf(settleUntil, now + FAST_SETTLE_MS)
                // Read once even on the last wake-up. A busy UI thread may resume after the deadline.
                val remaining = settleUntil - now
                if (remaining <= 0L || runtime.probeEnded() || completed == candidates.size) return best
                runtime.pause(minOf(RESULT_POLL_MS, remaining))
            }
        } finally {
            runtime.cancelProbe()
        }
    }

    companion object {
        private const val ACK_TIMEOUT_MS = 8_000L
        private const val XRAY_DELAY_MS = 12_000L
        private const val DELIVERY_MARGIN_MS = 1_000L
        const val RETRY_DELAY_MS = 300L
        const val START_CONFIRM_TIMEOUT_MS = 15_000L
        private const val RESULT_POLL_MS = 100L
        private const val FAST_SETTLE_MS = 350L
    }
}
