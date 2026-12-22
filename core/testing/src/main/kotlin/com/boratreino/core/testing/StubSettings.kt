package com.boratreino.core.testing

import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.ReminderSettings
import com.boratreino.core.model.RestTimerSettings
import com.boratreino.core.model.TodayOrder
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.settings.BackupSettings
import com.boratreino.core.settings.BodySettings
import com.boratreino.core.settings.HealthSettings
import com.boratreino.core.settings.TodayOrderSettings
import com.boratreino.core.settings.TrainingSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant
import java.time.LocalDate

/**
 * [TrainingSettings] for tests, fixed at the given values (the app's defaults otherwise, with a weekly goal of
 * [weeklyGoal]). The setters change nothing: override them (and the flows) for a test that checks a write.
 */
open class StubTrainingSettings(
    weeklyGoal: Int = 4,
    reminders: ReminderSettings = ReminderSettings(),
    restTimer: RestTimerSettings = RestTimerSettings(),
    warmupCalculator: Boolean = true,
) : TrainingSettings {
    override val weeklyGoal: Flow<Int> = MutableStateFlow(weeklyGoal)
    override suspend fun setWeeklyGoal(goal: Int) = Unit
    override val reminders: Flow<ReminderSettings> = MutableStateFlow(reminders)
    override suspend fun setReminders(settings: ReminderSettings) = Unit
    override val restTimer: Flow<RestTimerSettings> = MutableStateFlow(restTimer)
    override suspend fun setRestTimer(settings: RestTimerSettings) = Unit
    override val warmupCalculator: Flow<Boolean> = MutableStateFlow(warmupCalculator)
    override suspend fun setWarmupCalculator(enabled: Boolean) = Unit
}

/** [HealthSettings] for tests, fixed at the given values (off, nothing synced by default); the setters change nothing. */
open class StubHealthSettings(
    enabled: Boolean = false,
    syncedSessionIds: Set<Long> = emptySet(),
) : HealthSettings {
    override val enabled: Flow<Boolean> = MutableStateFlow(enabled)
    override suspend fun setEnabled(enabled: Boolean) = Unit
    override val syncedSessionIds: Flow<Set<Long>> = MutableStateFlow(syncedSessionIds)
    override suspend fun setSyncedSessionIds(ids: Set<Long>) = Unit
}

/**
 * [BodySettings] for tests, fixed at the given values (no profile, no weights, energy estimate shown by default);
 * the setters change nothing.
 */
open class StubBodySettings(
    profile: BodyProfile? = null,
    weights: List<WeightEntry> = emptyList(),
    showEnergyEstimate: Boolean = true,
) : BodySettings {
    override val profile: Flow<BodyProfile?> = MutableStateFlow(profile)
    override suspend fun setProfile(profile: BodyProfile) = Unit
    override val weights: Flow<List<WeightEntry>> = MutableStateFlow(weights)
    override suspend fun addWeight(date: LocalDate, kg: Double) = Unit
    override suspend fun removeWeight(date: LocalDate) = Unit
    override val showEnergyEstimate: Flow<Boolean> = MutableStateFlow(showEnergyEstimate)
    override suspend fun setShowEnergyEstimate(show: Boolean) = Unit
}

/** [BackupSettings] for tests, fixed at the given values (automatic backup off, never run); the setters change nothing. */
open class StubBackupSettings(
    enabled: Boolean = false,
    folderUri: String? = null,
    lastBackup: Instant? = null,
    lastFailed: Boolean = false,
) : BackupSettings {
    override val autoBackupEnabled: Flow<Boolean> = MutableStateFlow(enabled)
    override val autoBackupFolderUri: Flow<String?> = MutableStateFlow(folderUri)
    override val lastAutoBackup: Flow<Instant?> = MutableStateFlow(lastBackup)
    override val lastAutoBackupFailed: Flow<Boolean> = MutableStateFlow(lastFailed)
    override suspend fun setAutoBackup(enabled: Boolean, folderUri: String?) = Unit
    override suspend fun setLastAutoBackup(at: Instant) = Unit
    override suspend fun setLastAutoBackupFailed(failed: Boolean) = Unit
}

/**
 * [TodayOrderSettings] for tests, holding [order] (none by default). [setOrder] stores the value, so a test reads it
 * back from [order] or [saved]; override it for anything else.
 */
open class StubTodayOrderSettings(order: TodayOrder? = null) : TodayOrderSettings {
    private val stored = MutableStateFlow(order)
    override val order: Flow<TodayOrder?> = stored
    override suspend fun setOrder(order: TodayOrder) {
        stored.value = order
    }

    /** What is stored now. */
    val saved: TodayOrder? get() = stored.value
}
