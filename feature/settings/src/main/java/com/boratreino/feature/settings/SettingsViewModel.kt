package com.boratreino.feature.settings

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boratreino.core.backup.AutoBackupScheduler
import com.boratreino.core.backup.FullBackup
import com.boratreino.core.data.BackupPreview
import com.boratreino.core.model.BackupData
import com.boratreino.core.model.BackupSummary
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.EnergyRules
import com.boratreino.core.model.MeasurementSanityRules
import com.boratreino.core.model.Sex
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.model.ReminderSettings
import com.boratreino.core.model.RestTimerRules
import com.boratreino.core.model.RestTimerSettings
import com.boratreino.core.model.WeekGoalRules
import com.boratreino.core.health.HealthAvailability
import com.boratreino.core.health.HealthConnectAccess
import com.boratreino.core.notify.ReminderScheduler
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.notify.RestTimerState
import com.boratreino.core.settings.AppLanguage
import com.boratreino.core.settings.BackupSettings
import com.boratreino.core.settings.BodySettings
import com.boratreino.core.settings.HealthSettings
import com.boratreino.core.settings.TrainingSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Intent
import java.time.Clock
import java.time.Instant
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Everything the Settings screen shows. [notificationsGranted] is what the system says right now;
 * the notifications section appears only when something needs them and they are missing.
 * [importConfirm] is the summary of a backup waiting for the replace confirmation (null = closed).
 */
internal data class SettingsUiState(
    val loaded: Boolean = false,
    val weeklyGoal: Int = WeekGoalRules.DEFAULT_GOAL,
    val reminders: ReminderSettings = ReminderSettings(),
    val restTimer: RestTimerSettings = RestTimerSettings(),
    val warmupCalculator: Boolean = true,
    val notificationsGranted: Boolean = true,
    val exactAlarmsAllowed: Boolean = true,
    val backgroundRestricted: Boolean = false,
    val timePickerOpen: Boolean = false,
    val is24Hour: Boolean = true,
    val importConfirm: BackupSummary? = null,
    val installedVersion: String = "",
    val language: AppLanguage = AppLanguage.ENGLISH,
    val health: HealthCardState = HealthCardState.Hidden,
    val body: BodyCardState = BodyCardState(),
    val autoBackup: AutoBackupCardState = AutoBackupCardState(),
    /** A body weight that looks unlikely, waiting for the owner's OK (null = closed). */
    val weightConfirm: WeightConfirm? = null,
) {
    val showNotificationsSection: Boolean
        get() = (reminders.enabled || restTimer.enabled) && !notificationsGranted

    /** The rest alarm is on but the phone would stop it ringing with the screen off. */
    val showRestAlarmWarning: Boolean
        get() = restTimer.enabled && (!exactAlarmsAllowed || backgroundRestricted)
}

/** What the automatic backup card shows. [lastBackup] is the day of the last one, null when there was none. */
internal data class AutoBackupCardState(
    val enabled: Boolean = false,
    val folderName: String? = null,
    val lastBackup: LocalDate? = null,
    val failed: Boolean = false,
)

/** A weight of [kg] that [MeasurementSanityRules.isUnlikelyWeight] flagged; [previousKg] is the newest one before it, null when there is none. */
internal data class WeightConfirm(val kg: Double, val previousKg: Double?)

/** What the Health Connect card shows. */
internal sealed interface HealthCardState {
    /** Health Connect is not supported on this phone: no card. */
    data object Hidden : HealthCardState

    /** Health Connect is missing or too old: a button to get it. */
    data object NeedsInstall : HealthCardState

    /** Available, sync is off. */
    data object Off : HealthCardState

    /** Available, sync is on. */
    data object On : HealthCardState

    /** Sync is off because the permission request was refused. */
    data object PermissionDenied : HealthCardState
}

internal sealed interface SettingsEvent {
    data object BackupSaved : SettingsEvent
    data object BackupImported : SettingsEvent
    data object InvalidBackup : SettingsEvent
    data object NewerBackup : SettingsEvent
    data object Failed : SettingsEvent
}

/** Things only the screen owns, merged into the state next to the stored settings. */
private data class Overlay(
    val notificationsGranted: Boolean = true,
    val exactAlarmsAllowed: Boolean = true,
    val backgroundRestricted: Boolean = false,
    val timePickerOpen: Boolean = false,
    val importConfirm: BackupSummary? = null,
    val language: AppLanguage = AppLanguage.current(),
    val healthAvailability: HealthAvailability = HealthAvailability.Unsupported,
    val healthDenied: Boolean = false,
    /** What was typed in the body card; null = follow the saved profile. */
    val bodyDraft: BodyDraft? = null,
    val bodyDialog: BodyField? = null,
    val bodyDialogError: Boolean = false,
    /** The weight waiting for the OK, with the draft that goes with it. */
    val weightPending: Pair<WeightConfirm, BodyDraft>? = null,
)

/** The body flows, merged so the main combine stays at five. */
private data class BodyStored(
    val profile: BodyProfile?,
    val weights: List<WeightEntry>,
    val showEstimate: Boolean,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: TrainingSettings,
    private val backup: FullBackup,
    private val reminderScheduler: ReminderScheduler,
    private val healthSettings: HealthSettings,
    private val healthAccess: HealthConnectAccess,
    private val bodySettings: BodySettings,
    private val backupSettings: BackupSettings,
    private val autoBackup: AutoBackupScheduler,
    @ApplicationContext private val context: Context,
    private val clock: Clock,
    private val restTimer: RestTimer = NoRestTimer,
) : ViewModel() {

    private val eventChannel = Channel<SettingsEvent>(Channel.BUFFERED)
    internal val events: Flow<SettingsEvent> = eventChannel.receiveAsFlow()

    private val overlay = MutableStateFlow(Overlay())

    private val installedVersion: String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (e: Exception) {
        ""
    }

    /** The parsed backup behind the confirm dialog. */
    private var pendingImport: BackupData? = null

    internal val state: StateFlow<SettingsUiState> = combine(
        settings.weeklyGoal,
        settings.reminders,
        settings.restTimer,
        combine(
            healthSettings.enabled,
            settings.warmupCalculator,
            combine(
                bodySettings.profile,
                bodySettings.weights,
                bodySettings.showEnergyEstimate,
            ) { profile: BodyProfile?, weights: List<WeightEntry>, show: Boolean ->
                BodyStored(profile, weights, show)
            },
        ) { health: Boolean, warmup: Boolean, body: BodyStored ->
            Triple(health, warmup, body)
        },
        combine(overlay, autoBackupCard()) { overlay: Overlay, card: AutoBackupCardState -> overlay to card },
    ) { goal, reminders, restTimer, toggles, overlayAndCard ->
        val (overlay, autoBackupCard) = overlayAndCard
        val (healthEnabled, warmupCalculator, bodyStored) = toggles
        SettingsUiState(
            loaded = true,
            weeklyGoal = goal,
            reminders = reminders,
            restTimer = restTimer,
            warmupCalculator = warmupCalculator,
            notificationsGranted = overlay.notificationsGranted,
            exactAlarmsAllowed = overlay.exactAlarmsAllowed,
            backgroundRestricted = overlay.backgroundRestricted,
            timePickerOpen = overlay.timePickerOpen,
            importConfirm = overlay.importConfirm,
            installedVersion = installedVersion,
            language = overlay.language,
            health = healthCardState(overlay.healthAvailability, healthEnabled, overlay.healthDenied),
            body = bodyCardState(bodyStored, overlay, LocalDate.now(clock)),
            autoBackup = autoBackupCard,
            weightConfirm = overlay.weightPending?.first,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    /**
     * The folder name comes from the document provider (one small query). Not moved to another dispatcher: the state
     * must stay on the view model's dispatcher so tests driven by a test dispatcher see it.
     */
    private fun autoBackupCard(): Flow<AutoBackupCardState> = combine(
        backupSettings.autoBackupEnabled,
        backupSettings.autoBackupFolderUri,
        backupSettings.lastAutoBackup,
        backupSettings.lastAutoBackupFailed,
    ) { enabled: Boolean, folder: String?, last: Instant?, failed: Boolean ->
        AutoBackupCardState(
            enabled = enabled,
            folderName = folder?.let { autoBackup.folderName(it) },
            lastBackup = last?.atZone(clock.zone)?.toLocalDate(),
            failed = failed,
        )
    }

    private fun bodyCardState(stored: BodyStored, overlay: Overlay, today: LocalDate): BodyCardState {
        val draft = overlay.bodyDraft ?: BodyDraft.from(stored.profile)
        val profile = draft.toProfile()
        return BodyCardState(
            draft = draft,
            weights = stored.weights.take(RECENT_WEIGHTS),
            showEstimate = stored.showEstimate,
            basalKcal = profile?.let { roundTo10(EnergyRules.bmr(it, today)) },
            restDayKcal = profile?.let { EnergyRules.restDayKcal(it, today) },
            maxBirthYear = BodyInput.maxBirthYear(today),
            dialog = overlay.bodyDialog,
            dialogError = overlay.bodyDialogError,
        )
    }

    private fun currentDraft(): BodyDraft = state.value.body.draft

    fun setBodySex(sex: Sex) = changeDraft(currentDraft().copy(sex = sex))

    fun stepBodyGoal(up: Boolean) {
        val draft = currentDraft()
        val step = if (up) BodyInput.GOAL_STEP else -BodyInput.GOAL_STEP
        changeDraft(draft.copy(goalPercent = (draft.goalPercent + step).coerceIn(BodyInput.MIN_GOAL, BodyInput.MAX_GOAL)))
    }

    fun setShowEnergyEstimate(show: Boolean) = save { bodySettings.setShowEnergyEstimate(show) }

    internal fun openBodyField(field: BodyField) = overlay.update { it.copy(bodyDialog = field, bodyDialogError = false) }

    fun dismissBodyField() = overlay.update { it.copy(bodyDialog = null, bodyDialogError = false) }

    /** Applies the typed text to the open field; an invalid value keeps the pad open with an error. */
    fun confirmBodyValue(text: String) {
        val field = overlay.value.bodyDialog ?: return
        val today = LocalDate.now(clock)
        val draft = BodyInput.apply(currentDraft(), field, text, BodyInput.maxBirthYear(today))
        if (draft == null) {
            overlay.update { it.copy(bodyDialogError = true) }
            return
        }
        if (field == BodyField.LOG_WEIGHT) {
            val kg = draft.weightKg
            if (kg == null) {
                overlay.update { it.copy(bodyDialog = null, bodyDialogError = false, bodyDraft = draft) }
                return
            }
            // The newest weight on another day: today's entry is the one being replaced.
            val previous = state.value.body.weights.firstOrNull { it.date != today }?.kg
            if (MeasurementSanityRules.isUnlikelyWeight(kg, previous)) {
                // Asks first; the draft is kept out of the card until the owner says yes.
                overlay.update {
                    it.copy(
                        bodyDialog = null,
                        bodyDialogError = false,
                        weightPending = WeightConfirm(kg, previous) to draft,
                    )
                }
                return
            }
            overlay.update { it.copy(bodyDialog = null, bodyDialogError = false, bodyDraft = draft) }
            saveWeight(today, kg, draft)
        } else {
            overlay.update { it.copy(bodyDialog = null, bodyDialogError = false, bodyDraft = draft) }
            saveProfile(draft)
        }
    }

    /** The owner confirmed the unlikely weight. */
    fun confirmUnlikelyWeight() {
        val (confirm, draft) = overlay.value.weightPending ?: return
        overlay.update { it.copy(weightPending = null, bodyDraft = draft) }
        saveWeight(LocalDate.now(clock), confirm.kg, draft)
    }

    fun dismissUnlikelyWeight() = overlay.update { it.copy(weightPending = null) }

    private fun saveWeight(date: LocalDate, kg: Double, draft: BodyDraft) = save {
        bodySettings.addWeight(date, kg)
        // addWeight only touches an existing profile; this one may just have become complete.
        draft.toProfile()?.let { bodySettings.setProfile(it) }
    }

    private fun changeDraft(draft: BodyDraft) {
        overlay.update { it.copy(bodyDraft = draft) }
        saveProfile(draft)
    }

    /** A profile is written only when every field is filled in and valid. */
    private fun saveProfile(draft: BodyDraft) {
        val profile = draft.toProfile() ?: return
        save { bodySettings.setProfile(profile) }
    }

    fun chooseLanguage(language: AppLanguage) {
        overlay.update { it.copy(language = language) }
        AppLanguage.choose(language)
    }

    /** Asks Health Connect what it can do right now; the screen calls it on resume. */
    fun refreshHealth() {
        viewModelScope.launch {
            val availability = try {
                healthAccess.availability()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HealthAvailability.Unsupported
            }
            overlay.update { it.copy(healthAvailability = availability) }
        }
    }

    internal fun healthPermissionContract() = healthAccess.permissionContract()

    internal val healthPermissions: Set<String> get() = healthAccess.permissions

    internal fun healthInstallIntent(): Intent = healthAccess.installIntent()

    /** The result of the permission request: sync turns on only when everything was granted. */
    fun onHealthPermissionResult(granted: Set<String>) {
        val all = granted.containsAll(healthAccess.permissions)
        overlay.update { it.copy(healthDenied = !all) }
        if (all) save { healthSettings.setEnabled(true) }
    }

    fun turnHealthOff() {
        overlay.update { it.copy(healthDenied = false) }
        save { healthSettings.setEnabled(false) }
    }

    /** The owner picked the backup folder and the system granted it: take it for good and turn the backup on. */
    fun enableAutoBackup(resolver: ContentResolver, folder: Uri) {
        try {
            resolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (e: Exception) {
            eventChannel.trySend(SettingsEvent.Failed)
            return
        }
        autoBackup.enable(folder.toString())
    }

    fun disableAutoBackup() = autoBackup.disable()

    fun backUpNow() = autoBackup.runNow()

    fun suggestedFileName(): String = backup.suggestedFileName()

    fun setNotificationsGranted(granted: Boolean) {
        overlay.update { it.copy(notificationsGranted = granted) }
    }

    /** What the phone says about the rest alarm right now; the screen reads it on resume. */
    fun setRestAlarmAccess(exactAllowed: Boolean, restricted: Boolean) {
        overlay.update { it.copy(exactAlarmsAllowed = exactAllowed, backgroundRestricted = restricted) }
    }

    fun stepGoal(up: Boolean) = save {
        val goal = settings.weeklyGoal.first()
        settings.setWeeklyGoal((if (up) goal + 1 else goal - 1).coerceIn(WeekGoalRules.MIN_GOAL, WeekGoalRules.MAX_GOAL))
    }

    fun setRemindersEnabled(enabled: Boolean) = changeReminders { it.copy(enabled = enabled) }

    fun toggleWeekday(day: DayOfWeek) = changeReminders { current ->
        val days = if (day in current.weekdays) current.weekdays - day else current.weekdays + day
        // At least one day stays on, or the reminder could never fire.
        if (days.isEmpty()) current else current.copy(weekdays = days)
    }

    fun setReminderTime(time: LocalTime) {
        overlay.update { it.copy(timePickerOpen = false) }
        changeReminders { it.copy(time = time) }
    }

    fun openTimePicker() = overlay.update { it.copy(timePickerOpen = true) }

    fun dismissTimePicker() = overlay.update { it.copy(timePickerOpen = false) }

    fun setRestEnabled(enabled: Boolean) = save {
        settings.setRestTimer(settings.restTimer.first().copy(enabled = enabled))
    }

    fun setRestBeep(beep: Boolean) = save {
        settings.setRestTimer(settings.restTimer.first().copy(beep = beep))
    }

    /** Starts the shortest rest, so the owner can lock the phone and check the buzz and the beep. */
    fun testRestAlarm() = restTimer.start(RestTimerRules.MIN_SECONDS)

    fun setWarmupCalculator(enabled: Boolean) = save {
        settings.setWarmupCalculator(enabled)
    }

    fun setRestSeconds(seconds: Int) = save {
        settings.setRestTimer(
            settings.restTimer.first().copy(
                defaultSeconds = seconds.coerceIn(RestTimerRules.MIN_SECONDS, RestTimerRules.MAX_SECONDS),
            ),
        )
    }

    /** Writes the whole backup to [uri], a document the user just picked. */
    fun exportTo(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            try {
                val text = backup.export()
                withContext(Dispatchers.IO) {
                    val stream = resolver.openOutputStream(uri, "wt") ?: error("No output stream")
                    stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
                eventChannel.trySend(SettingsEvent.BackupSaved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                eventChannel.trySend(SettingsEvent.Failed)
            }
        }
    }

    /** Reads the file at [uri] and, when it is a usable backup, asks for the replace confirmation. */
    fun readBackup(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            try {
                val preview = withContext(Dispatchers.IO) {
                    val stream = resolver.openInputStream(uri) ?: error("No input stream")
                    val text = stream.use { it.readBytes().toString(Charsets.UTF_8) }
                    backup.preview(text)
                }
                when (preview) {
                    is BackupPreview.Ready -> {
                        pendingImport = preview.data
                        overlay.update { it.copy(importConfirm = preview.summary) }
                    }
                    is BackupPreview.Invalid -> eventChannel.trySend(SettingsEvent.InvalidBackup)
                    is BackupPreview.TooNew -> eventChannel.trySend(SettingsEvent.NewerBackup)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                eventChannel.trySend(SettingsEvent.Failed)
            }
        }
    }

    fun dismissImport() {
        pendingImport = null
        overlay.update { it.copy(importConfirm = null) }
    }

    fun confirmImport() {
        val data = pendingImport ?: return
        dismissImport()
        viewModelScope.launch {
            try {
                backup.import(data)
                eventChannel.trySend(SettingsEvent.BackupImported)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                eventChannel.trySend(SettingsEvent.Failed)
            }
        }
    }

    private fun changeReminders(change: (ReminderSettings) -> ReminderSettings) = save {
        settings.setReminders(change(settings.reminders.first()))
        reminderScheduler.reschedule()
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                eventChannel.trySend(SettingsEvent.Failed)
            }
        }
    }
}

private const val RECENT_WEIGHTS = 5

/** Default for tests that build the view model without a timer. */
private object NoRestTimer : RestTimer {
    override val state: StateFlow<RestTimerState> = MutableStateFlow(RestTimerState())
    override val finished: SharedFlow<Unit> = MutableSharedFlow()
    override fun start(seconds: Int, machineId: Long?) = Unit
    override fun extend(seconds: Int) = Unit
    override fun skip() = Unit
}

private fun roundTo10(kcal: Double): Int = (kcal / 10.0).roundToInt() * 10

/** Pure mapping from what Health Connect offers and what the user chose to the card. */
internal fun healthCardState(
    availability: HealthAvailability,
    enabled: Boolean,
    denied: Boolean,
): HealthCardState = when (availability) {
    HealthAvailability.Unsupported -> HealthCardState.Hidden
    HealthAvailability.NotInstalled, HealthAvailability.NeedsUpdate -> HealthCardState.NeedsInstall
    HealthAvailability.NeedsPermission -> if (denied) HealthCardState.PermissionDenied else HealthCardState.Off
    HealthAvailability.Ready -> when {
        enabled -> HealthCardState.On
        denied -> HealthCardState.PermissionDenied
        else -> HealthCardState.Off
    }
}
