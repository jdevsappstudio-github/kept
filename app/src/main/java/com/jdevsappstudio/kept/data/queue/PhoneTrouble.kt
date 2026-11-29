package com.jdevsappstudio.kept.data.queue

import com.jdevsappstudio.kept.data.ai.ReadFailure
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * H79: is on-device reading failing? At once when it isn't there at all, otherwise after [FAILURES_IN_A_ROW] failed
 * reads in a row. A picture-specific failure counts once per save, so one odd screenshot never trips it.
 */
class PhoneTrouble {

    private val _failing = MutableStateFlow(false)
    val failing: StateFlow<Boolean> = _failing.asStateFlow()

    private var inARow = 0
    private val oddSaves = mutableSetOf<Long>()

    @Synchronized
    fun unavailable() {
        _failing.value = true
    }

    @Synchronized
    fun failed(saveId: Long, reason: ReadFailure) {
        if (reason == ReadFailure.NO_MODEL) return unavailable()
        if ((reason == ReadFailure.UNREADABLE || reason == ReadFailure.BLOCKED) && !oddSaves.add(saveId)) return
        inARow++
        if (inARow >= FAILURES_IN_A_ROW) _failing.value = true
    }

    /** A read worked, the reading choice changed, or the person asked to try again. */
    @Synchronized
    fun reset() {
        inARow = 0
        oddSaves.clear()
        _failing.value = false
    }

    /**
     * A new batch started. If the last one had trouble it starts clean, so it can ask again, and this returns true.
     * A single failure is kept: two one-save batches that both fail are still two failures in a row.
     */
    @Synchronized
    fun newBatch(): Boolean {
        if (!_failing.value) return false
        reset()
        return true
    }

    companion object {
        const val FAILURES_IN_A_ROW = 2
    }
}
