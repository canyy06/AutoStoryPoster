package io.github.autostoryposter.share

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Allows one share run at a time. A request that arrives while a run is going on is dropped,
 * not queued: queued requests used to post everything again once per extra "Share now" tap.
 */
class RunGate {
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    /** Runs [block] and returns true, or returns false at once if a run is already active. */
    suspend fun runIfIdle(block: suspend () -> Unit): Boolean {
        if (!_running.compareAndSet(expect = false, update = true)) return false
        try {
            block()
        } finally {
            _running.value = false
        }
        return true
    }
}
