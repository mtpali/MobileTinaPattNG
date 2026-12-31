package com.v2ray.ang.ui.mobile.main

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

enum class AutoStop { IDLE, STOPPING, RECONNECT }

/** Only the large Auto button owns burst filtering. Decide from live state, even before recomposition. */
internal class AutoButtonTaps {
    enum class Action { STOP, QUEUE, UNQUEUE, TOGGLE, IGNORE }

    private var acceptedAt: Long? = null

    fun tap(now: Long, running: Boolean, stop: AutoStop): Action {
        // Stop and its inverse are different commands, even when less than 500 ms apart.
        if (stop == AutoStop.IDLE && running) {
            acceptedAt = null
            return Action.STOP
        }
        if (stop == AutoStop.STOPPING) {
            acceptedAt = now
            return Action.QUEUE
        }
        val previous = acceptedAt
        if (previous != null && now - previous < 500L) return Action.IGNORE
        acceptedAt = now
        return if (stop == AutoStop.RECONNECT) Action.UNQUEUE else Action.TOGGLE
    }
}

/** Main-thread bridge for just one Auto stop. Its lifetime ends with the requesting screen. */
internal class AutoStopWait {
    private var pending: CompletableDeferred<Boolean>? = null
    private var checkingAbsence = false

    fun stopped() {
        pending?.complete(true)
    }

    fun notRunning() {
        // Ignore an unrelated state query already in flight when the user pressed Stop.
        if (checkingAbsence) pending?.complete(false)
    }

    suspend fun run(stop: () -> Unit, query: () -> Unit, awaitCleanup: suspend () -> Unit): Boolean {
        check(pending == null)
        val reply = CompletableDeferred<Boolean>()
        pending = reply
        return try {
            withTimeoutOrNull(15_000L) {
                stop()
                val acknowledged = withTimeoutOrNull(1_000L) { reply.await() } ?: run {
                    // A dead daemon cannot send StopSuccess. Only query after silence.
                    checkingAbsence = true
                    query()
                    reply.await()
                }
                // StopSuccess can precede Xray's asynchronous stopLoop. The daemon clears
                // its flag after cleanup. Never use that flag alone as proof of a stop.
                if (acknowledged) awaitCleanup()
                true
            } == true
        } finally {
            pending = null
            checkingAbsence = false
        }
    }
}
