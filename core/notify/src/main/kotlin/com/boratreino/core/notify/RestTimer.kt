package com.boratreino.core.notify

import com.boratreino.core.model.RestTimerRules
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

/**
 * [endsAt] is null when no rest is running; [durationSeconds] is the whole rest so far (start plus extensions);
 * [machineId] is the machine whose set started the rest, if known.
 */
data class RestTimerState(val endsAt: Instant? = null, val durationSeconds: Int = 0, val machineId: Long? = null) {
    val isRunning: Boolean get() = endsAt != null
}

/** The rest countdown between sets: one at a time, shown on the machine screen and as a notification. */
interface RestTimer {
    val state: StateFlow<RestTimerState>

    /** Emits once when a running timer reaches zero (in this process only). Not on skip. */
    val finished: SharedFlow<Unit>

    /**
     * Replaces a running timer. [seconds] is clamped to the model's min..max. With a [machineId] the notifications
     * offer to log the next set of that machine.
     */
    fun start(seconds: Int, machineId: Long? = null)

    fun extend(seconds: Int = RestTimerRules.EXTEND_SECONDS)

    /** Back to idle: cancels the notification and the alarm, no buzz. */
    fun skip()
}
