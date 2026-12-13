package com.boratreino.core.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.boratreino.core.data.TrainingRepository
import com.boratreino.core.settings.TrainingSettings
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Fired by AlarmManager when a rest ends. It swaps the countdown notification for "Rest over"
 * (alert-once, so the in-process timer finishing too does not buzz twice) and, when the setting
 * is on, beeps (the in-process timer cancels this alarm when it finishes first, so one beep only).
 */
internal class RestAlarmReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    internal interface SettingsEntryPoint {
        fun trainingSettings(): TrainingSettings

        fun trainingRepository(): TrainingRepository
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REST_OVER) return
        // 0 means a stale intent (the rest was cancelled while this alarm was being delivered): signal nothing.
        val endsAt = intent.getLongExtra(EXTRA_ENDS_AT, 0L)
        if (endsAt <= 0L) return
        // Keep the broadcast open first: finishing it lets the system freeze the process, which cut the beep.
        // goAsync() is null when onReceive is called outside a real broadcast dispatch (tests), hence the null-safe calls.
        val pending: PendingResult? = goAsync()
        val machineId = if (intent.hasExtra(EXTRA_MACHINE_ID)) intent.getLongExtra(EXTRA_MACHINE_ID, 0L) else null
        Notifications.postRestOver(context, machineId)
        // One signal per rest: if the in-process timer already ended this rest, it buzzed and beeped.
        if (!RestSignal.claim(endsAt)) {
            pending?.finish()
            return
        }
        RestSignal.buzz(context)
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                // Well under the ~10 s limit of a broadcast.
                withTimeoutOrNull(WAIT_LIMIT_MS) {
                    val entry = EntryPointAccessors.fromApplication(app, SettingsEntryPoint::class.java)
                    if (machineId != null) addLogAction(app, entry, machineId)
                    if (entry.trainingSettings().restTimer.first().beep) RestBeep.playAndWait()
                }
            } catch (e: Exception) {
                // Settings unreadable: no beep.
            } finally {
                pending?.finish()
            }
        }
    }

    /** Reposts "Rest over" with the "Log ..." action (alert-once, so silent). A failure keeps the plain notification. */
    private suspend fun addLogAction(context: Context, entry: SettingsEntryPoint, machineId: Long) {
        try {
            val label = RestLogAction.label(context, entry.trainingRepository(), machineId) ?: return
            Notifications.postRestOver(context, machineId, label)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No action; the plain notification stays.
        }
    }

    companion object {
        const val ACTION_REST_OVER = "com.boratreino.core.notify.REST_OVER"
        const val EXTRA_ENDS_AT = "ends_at_millis"
        const val EXTRA_MACHINE_ID = "machine_id"
        private const val WAIT_LIMIT_MS = 5_000L
    }
}
