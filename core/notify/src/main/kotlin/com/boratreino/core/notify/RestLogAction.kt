package com.boratreino.core.notify

import android.content.Context
import com.boratreino.core.data.TrainingRepository
import com.boratreino.core.model.LoggingRules
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MachineLog
import com.boratreino.core.model.RestActionRules
import com.boratreino.core.model.SetDraft
import com.boratreino.core.model.SetMeasure
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.model.measure
import kotlinx.coroutines.flow.first
import java.text.NumberFormat
import java.util.Locale

/** What the "Log ..." action of the rest notifications would log, and how it reads. Never trusted from a label. */
internal object RestLogAction {
    class Next(val log: MachineLog, val draft: SetDraft)

    /** The machine's log and the set the action would log now; null when there is none (cardio, no working set yet). */
    suspend fun next(training: TrainingRepository, machineId: Long): Next? {
        val log = training.observeMachineLog(machineId).first() ?: return null
        val draft = RestActionRules.nextDraft(log.lastTime, log.thisSession, log.machine.kind) ?: return null
        return Next(log, draft)
    }

    /** The action label ("Log 40 kg × 10") or null when there is nothing to log. Never throws except on cancellation. */
    suspend fun label(context: Context, training: TrainingRepository, machineId: Long): String? {
        val next = next(training, machineId) ?: return null
        return context.getString(R.string.notify_log_set, format(context, next.log.machine.kind, next.draft))
    }

    fun format(context: Context, kind: MachineKind, set: WorkoutSet): String =
        format(context, kind, LoggingRules.draftOf(set, kind))

    /** "40 kg × 10", "10 reps", "47.5 kg · 30 s" (no load: "30 s"), "40 kg · 20 m" (no load: "20 m"). */
    fun format(context: Context, kind: MachineKind, draft: SetDraft): String {
        val kg = formatKg(draft.weightKg)
        val loaded = draft.weightKg > NO_LOAD_KG
        return when (kind.measure) {
            SetMeasure.SECONDS ->
                if (loaded) context.getString(R.string.notify_set_text_seconds, kg, draft.seconds)
                else context.getString(R.string.notify_set_seconds, draft.seconds)
            SetMeasure.METRES ->
                if (loaded) context.getString(R.string.notify_set_text_metres, kg, draft.distanceM)
                else context.getString(R.string.notify_set_metres, draft.distanceM)
            else ->
                if (kind == MachineKind.BODYWEIGHT_REPS && !loaded) {
                    context.resources.getQuantityString(R.plurals.notify_reps_only, draft.reps, draft.reps)
                } else {
                    context.getString(R.string.notify_set_text, kg, draft.reps)
                }
        }
    }

    private fun formatKg(weightKg: Double): String =
        NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 2
            isGroupingUsed = false
        }.format(weightKg)

    private const val NO_LOAD_KG = 0.001
}

/** What the rest notification says after the action logged a set; [setId] null = no Undo offered. */
internal class RestNote(val machineId: Long, val setId: Long?, val text: String)

/** Hands the note from the receiver to the timer: the receiver sets it just before restarting the rest, the timer takes it. */
internal object PendingRestNote {
    @Volatile
    private var pending: RestNote? = null

    fun set(note: RestNote?) {
        pending = note
    }

    fun take(): RestNote? {
        val note = pending
        pending = null
        return note
    }
}
