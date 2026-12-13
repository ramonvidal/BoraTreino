package com.boratreino.core.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.boratreino.core.data.TrainingRepository
import com.boratreino.core.model.ExerciseCompletionRules
import com.boratreino.core.model.Machine
import com.boratreino.core.model.RestTimerRules
import com.boratreino.core.model.SetType
import com.boratreino.core.settings.TrainingSettings
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The buttons of the rest notifications, they work from the lock screen. "Log ..." logs the set the machine screen's
 * Log set would log now (computed again here, the label is never trusted), writes it first, then restarts the rest
 * (or stops it when the exercise or the routine is complete). "Undo" deletes that set and stops the rest.
 */
internal class RestActionReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    internal interface ActionEntryPoint {
        fun trainingRepository(): TrainingRepository

        fun trainingSettings(): TrainingSettings

        fun restTimer(): RestTimer
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_LOG_SET && action != ACTION_UNDO) return
        if (!intent.hasExtra(EXTRA_MACHINE_ID)) return
        val machineId = intent.getLongExtra(EXTRA_MACHINE_ID, 0L)
        val setId = if (intent.hasExtra(EXTRA_SET_ID)) intent.getLongExtra(EXTRA_SET_ID, 0L) else null
        // Keep the broadcast open until the write is done; null outside a real broadcast dispatch (tests).
        val pending: PendingResult? = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                withTimeoutOrNull(WAIT_LIMIT_MS) {
                    val entry = EntryPointAccessors.fromApplication(app, ActionEntryPoint::class.java)
                    if (action == ACTION_LOG_SET) logSet(app, entry, machineId) else if (setId != null) undo(app, entry, machineId, setId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The notification stays as it was; nothing is half-written (the set write is one transaction).
            } finally {
                pending?.finish()
            }
        }
    }

    private suspend fun logSet(context: Context, entry: ActionEntryPoint, machineId: Long) {
        val training = entry.trainingRepository()
        val next = RestLogAction.next(training, machineId) ?: return
        val machine = next.log.machine
        val draft = next.draft
        val completes = ExerciseCompletionRules.completes(
            next.log.target,
            machine.kind,
            next.log.thisSession,
            workingSet = draft.type != SetType.WARMUP,
        )
        // The data rule: the set is written before anything else.
        val logged = training.logSet(machineId, draft)
        val timer = entry.restTimer()
        val setText = RestLogAction.format(context, machine.kind, logged.set)
        val text = context.getString(if (logged.record != null) R.string.notify_record else R.string.notify_set_logged, setText)
        Notifications.cancel(context, Notifications.REST_OVER_ID)
        try {
            val finished = try {
                training.finishIfRoutineComplete() != null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            // A finished training has nothing left to undo from here: the note has no Undo.
            val note = RestNote(machineId, logged.set.id.takeIf { !finished }, text)
            val seconds = restSeconds(entry, machine)
            if (finished || completes || seconds == null) {
                timer.skip()
                Notifications.postSetLogged(context, note)
            } else {
                PendingRestNote.set(note)
                timer.start(seconds, machineId)
                // start() takes the note; if the timer did not (a different timer), do not leave it behind.
                PendingRestNote.set(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The set is saved; the timer and the note are comforts.
        }
    }

    /** The rest length for this machine, or null when the rest timer is off. */
    private suspend fun restSeconds(entry: ActionEntryPoint, machine: Machine): Int? {
        val rest = entry.trainingSettings().restTimer.first()
        return if (rest.enabled) RestTimerRules.durationFor(machine, rest.defaultSeconds) else null
    }

    private suspend fun undo(context: Context, entry: ActionEntryPoint, machineId: Long, setId: Long) {
        val training = entry.trainingRepository()
        val set = training.observeMachineLog(machineId).first()?.thisSession?.firstOrNull { it.id == setId }
        if (set != null) training.deleteSet(set)
        try {
            entry.restTimer().skip()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing to stop.
        }
        Notifications.cancel(context, Notifications.REST_ONGOING_ID)
        Notifications.cancel(context, Notifications.REST_OVER_ID)
    }

    companion object {
        const val ACTION_LOG_SET = "com.boratreino.core.notify.LOG_SET"
        const val ACTION_UNDO = "com.boratreino.core.notify.UNDO_SET"
        const val EXTRA_MACHINE_ID = "machine_id"
        const val EXTRA_SET_ID = "set_id"
        private const val WAIT_LIMIT_MS = 8_000L
    }
}
