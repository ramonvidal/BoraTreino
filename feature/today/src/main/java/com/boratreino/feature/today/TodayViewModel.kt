package com.boratreino.feature.today

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import java.time.ZonedDateTime
import java.time.Duration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boratreino.core.data.MachineRepository
import com.boratreino.core.data.RoutineRepository
import com.boratreino.core.data.RemovedSets
import com.boratreino.core.data.TrainingRepository
import com.boratreino.core.data.HistoryRepository
import com.boratreino.core.data.MeasurementRepository
import com.boratreino.core.model.BodyCompositionRules
import com.boratreino.core.model.DayKind
import com.boratreino.core.model.EnergyRules
import com.boratreino.core.model.Machine
import com.boratreino.core.model.SessionSets
import com.boratreino.core.model.TodayOrder
import com.boratreino.core.model.TodayOrderRules
import com.boratreino.core.model.Sex
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.settings.BodySettings
import com.boratreino.core.settings.TodayOrderSettings
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.LocalDate
import java.time.Instant
import com.boratreino.core.model.MachineKind
import com.boratreino.core.data.RepeatOutcome
import com.boratreino.core.model.RepeatMode
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutineItem
import kotlinx.coroutines.flow.MutableStateFlow
import com.boratreino.core.model.SessionSummary
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.model.SetSummary
import com.boratreino.core.model.targetFor
import com.boratreino.core.model.working
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One card of the open session: a machine and what was logged on it. */
internal data class SessionMachineUi(val machine: Machine, val summary: SetSummary?)

/** The open session as the Today tab shows it. [machines] has the most recent one first. */
internal data class SessionUi(val machineCount: Int, val setCount: Int, val machines: List<SessionMachineUi>)

/** One routine chip; [selected] is the active one. */
internal data class RoutineChipUi(
    val id: Long,
    val shortName: String,
    val selected: Boolean,
    /** The routine the rotation suggests next; the chip carries a subtle "Next" label while it is not selected. */
    val suggested: Boolean = false,
)

/** A machine of the active routine with its target and this session's progress. [highlighted]: the first one not done. */
internal data class RoutineMachineUi(
    val machine: Machine,
    val target: RoutineItem,
    val setCount: Int,
    val done: Boolean,
    val highlighted: Boolean,
    /** No sets yet: the row offers skipping or removing it. */
    val canSkip: Boolean = false,
    /** This session's totals on a cardio machine (shown instead of the sets x reps target); null otherwise. */
    val cardioSummary: SetSummary? = null,
)

/** "Skip [machine] today?" for the active routine [routineName]. */
internal data class SkipDialog(val machine: Machine, val routineName: String)

/**
 * What Today adds when the owner has routines; [TodayUiState.routines] is null without any, and
 * Today then looks as it did before routines.
 * [activeName] is the active routine's name (null = Free or a rest day); [machines] are its machines in order;
 * [alsoThisSession] are the session's other machines.
 */
internal data class RoutineUi(
    val chips: List<RoutineChipUi>,
    val freeSelected: Boolean,
    val activeName: String? = null,
    val restDay: Boolean = false,
    /** Shown on a rest day only; null when nothing is coming up. */
    val upcoming: UpcomingUi? = null,
    /** The active routine's id; needed to remove a machine from it. */
    val activeId: Long? = null,
    val machines: List<RoutineMachineUi> = emptyList(),
    val alsoThisSession: List<SessionMachineUi> = emptyList(),
    /** The active choice is flagged as an extra workout: it does not move the rotation. */
    val extra: Boolean = false,
)

/** The next training on a rest day: [date], the [routineName] and whether the date is [tomorrow]. */
internal data class UpcomingUi(val date: LocalDate, val routineName: String, val tomorrow: Boolean)

/** "Same as last time" is on offer: [machineCount] machines and [setCount] sets would be logged. */
internal data class RepeatOfferUi(val machineCount: Int, val setCount: Int)

/** What the hero card's one filled button does. */
internal enum class HeroAction {
    /** Nothing logged yet: opens the first exercise ("Start: X"). */
    START,
    /** Something is in progress or done: opens the next exercise ("Continue: X"). */
    CONTINUE,
    /** Every exercise is done: the existing Done flow ("Finish training"). */
    FINISH,
    /** No routine (or an empty one): the exercise picker ("Add exercise"). */
    ADD,
    /**
     * The routine is finished and no session is open: "+ Another workout or class". It chooses Free (see
     * `TodayScreen`) and opens the picker. A Free session has no routine, so it is separate from the finished one
     * (nothing is merged into it), it never counts as the routine the rotation suggests next, and its first logged
     * set creates it like any Free training. Choosing the routine again as an extra would show the finished
     * routine's exercises once more and start a session of that same routine.
     */
    ANOTHER,
}

/**
 * The hero's main action for the routines [routines] (null: no routines at all). [sessionOpen] false with every
 * exercise done means the routine already finished today: nothing left to finish, so the action is ANOTHER.
 */
internal fun heroActionFor(routines: RoutineUi?, sessionOpen: Boolean = true): HeroAction {
    if (routines == null || routines.activeName == null || routines.machines.isEmpty()) return HeroAction.ADD
    if (routines.machines.all { it.done }) return if (sessionOpen) HeroAction.FINISH else HeroAction.ANOTHER
    if (routines.machines.none { it.highlighted }) return HeroAction.ADD
    return if (routines.machines.any { it.setCount > 0 }) HeroAction.CONTINUE else HeroAction.START
}

/** A second past midnight, so the new day's date is surely the one read. */
private const val MIDNIGHT_MARGIN_MS = 1_000L
private const val RECHECK_MS = 60_000L
private const val MAX_UNCHANGED_WAKES = 2

/**
 * The quiet energy line: today's estimate in [kcal] (rounded to 10), what kind of day it is, and the daily
 * protein target in grams ([proteinGrams], null when it can't be worked out).
 */
internal data class DayEnergyUi(val kcal: Int, val kind: DayKind, val proteinGrams: Int? = null)

/** The UI-only flows of the state, merged so the main combine stays within five flows. */
private data class SideState(
    val dialog: SkipDialog?,
    val editing: Boolean,
    val offer: RepeatOfferUi?,
    val energy: DayEnergyUi?,
    val summary: SummaryUi?,
    val mascotSex: Sex?,
    val order: TodayOrder?,
)

/** The energy line, the profile's sex and the order given to today's exercises, merged into one flow for the same reason. */
private data class ExtraState(val energy: DayEnergyUi?, val sex: Sex?, val order: TodayOrder?)

/** [loaded] is false until the first database read, so the screen doesn't flash the empty state. */
internal data class TodayUiState(
    val loaded: Boolean = false,
    val session: SessionUi? = null,
    val recent: List<Machine> = emptyList(),
    val routines: RoutineUi? = null,
    val skipDialog: SkipDialog? = null,
    /** The training card is in edit mode (reorder / remove ficha machines). True only while a ficha is active (with or without an open session). */
    val editing: Boolean = false,
    /** The routine card can log the whole routine like last time; null when nothing is on offer. */
    val repeatOffer: RepeatOfferUi? = null,
    /** Estimated energy need of today; null without a profile or when the owner switched it off. */
    val energy: DayEnergyUi? = null,
    /** Today's date for the header; null hides the date line (previews and tests without a clock). */
    val today: LocalDate? = null,
    /** The "Training complete" sheet; null while it is closed. */
    val summary: SummaryUi? = null,
    /** Which character the mascot shows: from the profile's sex; null until a profile exists (the man is shown). */
    val mascotSex: Sex? = null,
    /** What the hero's filled button does. */
    val heroPrimary: HeroAction = HeroAction.ADD,
    /** The exercise Start / Continue opens: the first not-done one of the active routine; null when there is none. */
    val nextExerciseId: Long? = null,
)

internal sealed interface TodayEvent {
    /** Done was tapped and the session closed; the summary sheet follows through [TodayUiState.summary]. */
    data class Finished(val summary: SessionSummary) : TodayEvent
    /** Skipped for this training; the screen offers Undo. */
    data class Skipped(val machine: Machine) : TodayEvent

    /** Skipped from the row menu after sets were logged: those [sets] were deleted; Undo restores them. */
    data class Discarded(val machine: Machine, val removed: RemovedSets) : TodayEvent

    /** Taken out of the ficha [routineName]; Undo puts [item] back. */
    data class Removed(val routineName: String, val item: RoutineItem) : TodayEvent
    /** The whole routine was logged like last time; the screen offers Undo. */
    data class Repeated(val outcome: RepeatOutcome) : TodayEvent
    /** Share was tapped: the screen draws the picture of [summary] and opens the system share sheet. */
    data class Share(val summary: SummaryUi) : TodayEvent
    data object Failed : TodayEvent
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val training: TrainingRepository,
    machines: MachineRepository,
    private val routineRepository: RoutineRepository,
    private val restTimer: RestTimer,
    history: HistoryRepository,
    body: BodySettings,
    measurements: MeasurementRepository,
    private val clock: Clock,
    /** The order of today's exercises; tests that don't care about order leave the default (no order). */
    private val todayOrder: TodayOrderSettings = NoTodayOrder,
) : ViewModel() {

    private val eventChannel = Channel<TodayEvent>(Channel.BUFFERED)
    internal val events: Flow<TodayEvent> = eventChannel.receiveAsFlow()

    private val skipDialog = MutableStateFlow<SkipDialog?>(null)
    private val editing = MutableStateFlow(false)
    private val summaryState = MutableStateFlow<SummaryUi?>(null)

    /**
     * Today's date, re-emitted after the next midnight so the energy line follows the day when the app stays open.
     * If the date has not changed after waking up (a clock that does not move, as in tests, or an early wake-up),
     * it checks once more a minute later and then stops, so it never spins.
     */
    private val today: Flow<LocalDate> = flow {
        var date = LocalDate.now(clock)
        emit(date)
        var unchanged = 0
        while (unchanged < MAX_UNCHANGED_WAKES) {
            val now = ZonedDateTime.now(clock)
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            val wait = if (unchanged == 0) Duration.between(now, nextMidnight).toMillis() + MIDNIGHT_MARGIN_MS else RECHECK_MS
            delay(wait)
            val again = LocalDate.now(clock)
            if (again != date) {
                date = again
                emit(date)
                unchanged = 0
            } else {
                unchanged++
            }
        }
    }.distinctUntilChanged()

    /** The daily protein target in grams, from lean mass when waist and neck are measured; null without a profile. */
    private val protein: Flow<Int?> = combine(body.profile, body.weights, measurements.observeAll()) { profile, weights, measured ->
        profile ?: return@combine null
        val date = LocalDate.now(clock)
        val composition = BodyCompositionRules.composition(profile, measured, weights, date)
        BodyCompositionRules.proteinTarget(EnergyRules.weightOn(profile, weights, date), composition).grams
    }

    /**
     * Today's energy estimate. Read-only on the sessions flows: logging a set updates it without
     * any work on the logging path. Null without a profile or when the switch is off.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val energy: Flow<DayEnergyUi?> = today.flatMapLatest { date ->
        combine(
            body.profile,
            body.showEnergyEstimate,
            history.observeDay(date),
            training.observeOpenSession(),
            training.observeTodayPlan(),
        ) { profile, show, day, open, plan ->
            if (profile == null || !show) return@combine null
            val sessions = day.map { detail -> SessionSets(detail.session, detail.machines.flatMap { it.sets }) }.toMutableList()
            if (open != null && sessions.none { it.session.id == open.session.id }) {
                sessions += SessionSets(open.session, open.machines.flatMap { it.sets })
            }
            val result = EnergyRules.day(
                profile = profile,
                date = date,
                now = Instant.now(clock),
                sessions = sessions,
                trainingExpected = plan.suggested != null || open != null,
            )
            DayEnergyUi(result.kcal, result.kind)
        }
    }.combine(protein) { energyUi, proteinGrams -> energyUi?.copy(proteinGrams = proteinGrams) }

    private val extra: Flow<ExtraState> = combine(energy, body.profile, todayOrder.order) { energyUi, profile, order ->
        ExtraState(energyUi, profile?.sex, order)
    }

    internal val state: StateFlow<TodayUiState> = combine(
        training.observeOpenSession(),
        machines.observeRecentMachines(),
        training.observeTodayPlan(),
        machines.observeMachines(includeArchived = true),
        // combine() takes at most five flows with a typed lambda: the UI-only flows, the repeat offer and the energy line go in as one.
        combine(skipDialog, editing, training.observeRepeatOffer(), extra, summaryState) { dialog, editRequested, offer, extraUi, summaryUi ->
            SideState(dialog, editRequested, offer?.let { RepeatOfferUi(it.machineCount, it.setCount) }, extraUi.energy, summaryUi, extraUi.sex, extraUi.order)
        },
    ) { open, recent, plan, allMachines, uiOnly ->
        val dialog = uiOnly.dialog
        val editRequested = uiOnly.editing
        val byId = allMachines.associateBy { it.id }
        val routines = if (plan.routines.isEmpty()) {
            null
        } else {
            val active = plan.active
            val setCounts = if (open != null) {
                open.machines.associate { it.machine.id to it.sets.working().size }
            } else {
                plan.finishedToday
            }
            val setsByMachine = open?.machines.orEmpty().associate { it.machine.id to it.sets }
            val itemIds = active?.items?.map { it.machineId }.orEmpty().toSet()
            val date = LocalDate.now(clock)
            // Edit mode shows the routine's own order (its arrows change it for good); otherwise today's order applies.
            val order = uiOnly.order.takeUnless { editRequested }
            val plainRows = active?.items.orEmpty().mapNotNull { item ->
                val machine = byId[item.machineId] ?: return@mapNotNull null
                val count = setCounts[item.machineId] ?: 0
                val done = count >= item.targetFor(machine.kind)
                RoutineMachineUi(
                    machine, item, count, done, highlighted = false,
                    canSkip = count == 0,
                    cardioSummary = if (machine.kind == MachineKind.CARDIO) setsByMachine[machine.id]?.let { SetSummary.of(it) } else null,
                )
            }
            // The first exercise not done, in the order shown, is the one Start / Continue opens.
            val rows = plainRows.orderedBy(order, date) { it.machine.id }.let { shown ->
                val first = shown.indexOfFirst { !it.done }
                shown.mapIndexed { index, row -> if (index == first) row.copy(highlighted = true) else row }
            }
            RoutineUi(
                chips = plan.routines.map { RoutineChipUi(it.id, it.shortName, it.id == active?.routine?.id, suggested = it.id == plan.suggested?.id) },
                freeSelected = active == null && (!plan.restDay || plan.choice is RoutineChoice.Free),
                activeName = active?.routine?.name,
                restDay = plan.restDay,
                upcoming = plan.upcoming.takeIf { plan.restDay }?.let {
                    UpcomingUi(it.date, it.routine.name, it.date == LocalDate.now(clock).plusDays(1))
                },
                activeId = active?.routine?.id,
                machines = rows,
                alsoThisSession = open?.machines.orEmpty()
                    .filter { it.machine.id !in itemIds }
                    .map { SessionMachineUi(it.machine, SetSummary.of(it.sets)) }
                    .orderedBy(order, date) { it.machine.id },
                extra = active != null && (plan.choice as? RoutineChoice.Chosen)?.extra == true,
            )
        }
        TodayUiState(
            routines = routines,
            skipDialog = dialog,
            editing = editRequested && plan.active != null,
            loaded = true,
            repeatOffer = uiOnly.offer,
            energy = uiOnly.energy,
            summary = uiOnly.summary,
            mascotSex = uiOnly.mascotSex,
            heroPrimary = heroActionFor(routines, sessionOpen = open != null),
            nextExerciseId = routines?.machines?.firstOrNull { it.highlighted }?.machine?.id,
            today = LocalDate.now(clock),
            session = open?.let { s ->
                SessionUi(
                    machineCount = s.machines.size,
                    setCount = s.machines.sumOf { it.sets.working().size },
                    machines = s.machines.map { SessionMachineUi(it.machine, SetSummary.of(it.sets)) },
                )
            },
            recent = recent,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    init {
        // The summary sheet follows the repository: Done and the automatic finish both set the pending id.
        viewModelScope.launch {
            training.pendingSummarySessionId.distinctUntilChanged().collect { id ->
                if (id == null) return@collect
                try {
                    openSummary(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    eventChannel.send(TodayEvent.Failed)
                }
            }
        }
        viewModelScope.launch {
            try {
                training.closeStaleSession()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nothing to show: the session just stays open until the next try.
            }
        }
    }

    internal fun askSkip(machineId: Long) {
        val routines = state.value.routines ?: return
        val row = routines.machines.firstOrNull { it.machine.id == machineId } ?: return
        skipDialog.value = SkipDialog(row.machine, routines.activeName.orEmpty())
    }

    internal fun dismissSkip() {
        skipDialog.value = null
    }

    /** Hides the machine for this training only. */
    internal fun skipToday() {
        val machine = skipDialog.value?.machine ?: return
        skipDialog.value = null
        launchSafely {
            training.skipMachineToday(machine.id)
            eventChannel.send(TodayEvent.Skipped(machine))
        }
    }

    /** The row menu's "Skip today": with sets logged, deletes them (Undo restores); otherwise just hides the machine. */
    internal fun skipFromMenu(machineId: Long) {
        val row = state.value.routines?.machines?.firstOrNull { it.machine.id == machineId } ?: return
        launchSafely {
            if (row.setCount > 0) {
                val removed = training.discardMachineToday(machineId)
                eventChannel.send(TodayEvent.Discarded(row.machine, removed))
            } else {
                training.skipMachineToday(machineId)
                eventChannel.send(TodayEvent.Skipped(row.machine))
            }
        }
    }

    internal fun undoDiscard(machineId: Long, removed: RemovedSets) =
        launchSafely { training.undoDiscardMachineToday(machineId, removed) }

    internal fun unskip(machineId: Long) = launchSafely { training.unskipMachineToday(machineId) }

    /** Takes the machine out of the ficha itself. */
    internal fun removeFromRoutine() {
        val dialog = skipDialog.value ?: return
        val routineId = state.value.routines?.activeId ?: return
        skipDialog.value = null
        launchSafely {
            val item = routineRepository.removeMachine(routineId, dialog.machine.id) ?: return@launchSafely
            eventChannel.send(TodayEvent.Removed(dialog.routineName, item))
        }
    }

    internal fun startEditing() {
        if (state.value.routines?.activeId != null) editing.value = true
    }

    internal fun finishEditing() {
        editing.value = false
    }

    /** Moves a machine one place up or down in the active ficha; saved at once. */
    internal fun moveMachine(machineId: Long, up: Boolean) {
        val routineId = state.value.routines?.activeId ?: return
        launchSafely { routineRepository.moveItem(routineId, machineId, up) }
    }

    /** Edit mode's remove (x): takes the machine out of the ficha at once; the screen offers Undo. */
    internal fun removeMachine(machineId: Long) {
        val routines = state.value.routines ?: return
        val routineId = routines.activeId ?: return
        val name = routines.activeName.orEmpty()
        launchSafely {
            val item = routineRepository.removeMachine(routineId, machineId) ?: return@launchSafely
            eventChannel.send(TodayEvent.Removed(name, item))
        }
    }

    /** The shortcut: logs the active ficha's remaining machines like its last session. */
    internal fun repeatLast(mode: RepeatMode) = launchSafely {
        val outcome = training.repeatLastTraining(mode) ?: return@launchSafely
        eventChannel.send(TodayEvent.Repeated(outcome))
    }

    internal fun undoRepeat(outcome: RepeatOutcome) = launchSafely { training.undoRepeat(outcome) }

    internal fun restoreItem(item: RoutineItem) = launchSafely { routineRepository.restoreItem(item) }

    private fun launchSafely(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                eventChannel.send(TodayEvent.Failed)
            }
        }
    }

    internal fun choose(choice: RoutineChoice): Job {
        editing.value = false
        return viewModelScope.launch {
            try {
                training.chooseRoutine(choice)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                eventChannel.send(TodayEvent.Failed)
            }
        }
    }

    /** Flags the active routine as an extra workout (or not); the repository retargets an open session too. */
    internal fun setExtra(extra: Boolean) {
        val id = state.value.routines?.activeId ?: return
        choose(RoutineChoice.Chosen(id, extra))
    }

    internal fun finish() {
        editing.value = false
        viewModelScope.launch {
            try {
                try {
                    restTimer.skip()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Finishing the session matters more than the timer.
                }
                val summary = training.finishSession() ?: return@launch
                eventChannel.send(TodayEvent.Finished(summary))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                eventChannel.send(TodayEvent.Failed)
            }
        }
    }

    /** Loads the summary of the finished session and shows the sheet; the routine update is offered in it when it would change something. */
    private suspend fun openSummary(sessionId: Long) {
        val summary = training.trainingSummary(sessionId) ?: return
        val canUpdate = training.sessionRoutineId(sessionId) != null && training.routineUpdateOffer(sessionId) != null
        summaryState.value = SummaryUi(summary, canUpdateRoutine = canUpdate)
    }

    internal fun dismissSummary() {
        summaryState.value = null
        launchSafely { training.consumePendingSummary() }
    }

    /** Asks the screen to draw and share the picture of the open summary. */
    internal fun shareSummary() {
        val current = summaryState.value ?: return
        launchSafely { eventChannel.send(TodayEvent.Share(current)) }
    }

    /** The picture could not be made or no app could take it. */
    internal fun shareFailed() {
        viewModelScope.launch { eventChannel.send(TodayEvent.Failed) }
    }

    /** "Update your routine" in the sheet: the existing update; the sheet then shows "Routine updated" with Undo. */
    internal fun applyRoutineUpdate() {
        val current = summaryState.value ?: return
        val sessionId = current.summary.sessionId
        launchSafely {
            val routineId = training.sessionRoutineId(sessionId) ?: return@launchSafely
            val update = routineRepository.updateRoutineFromSession(routineId, sessionId)
            summaryState.update { shown ->
                shown?.takeIf { it.summary.sessionId == sessionId }
                    ?.copy(canUpdateRoutine = false, routineUpdate = update.takeUnless { it.isEmpty })
            }
        }
    }

    internal fun undoRoutineUpdate() {
        val current = summaryState.value ?: return
        val update = current.routineUpdate ?: return
        val sessionId = current.summary.sessionId
        launchSafely {
            val routineId = training.sessionRoutineId(sessionId) ?: return@launchSafely
            routineRepository.undoRoutineUpdate(routineId, update.previousItems)
            summaryState.update { shown ->
                shown?.takeIf { it.summary.sessionId == sessionId }?.copy(canUpdateRoutine = true, routineUpdate = null)
            }
        }
    }

    /** "Not finished yet": closes the sheet and reopens the session (the old Undo of Done). */
    internal fun reopenFromSummary() {
        val sessionId = summaryState.value?.summary?.sessionId ?: return
        summaryState.value = null
        reopen(sessionId)
    }

    internal fun reopen(sessionId: Long) {
        viewModelScope.launch {
            try {
                training.reopenSession(sessionId)
                training.consumePendingSummary()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                eventChannel.send(TodayEvent.Failed)
            }
        }
    }
}

/** The rows in the order [order] gives for [today] (see [TodayOrderRules.apply]); [id] is a row's machine id. */
internal fun <T> List<T>.orderedBy(order: TodayOrder?, today: LocalDate, id: (T) -> Long): List<T> {
    if (order == null) return this
    val byId = associateBy(id)
    return TodayOrderRules.apply(map(id), order, today).mapNotNull { byId[it] }
}

/** No order at all: what [TodayViewModel] uses when it is built without [TodayOrderSettings]. */
internal object NoTodayOrder : TodayOrderSettings {
    override val order: Flow<TodayOrder?> = flowOf(null)
    override suspend fun setOrder(order: TodayOrder) = Unit
}
