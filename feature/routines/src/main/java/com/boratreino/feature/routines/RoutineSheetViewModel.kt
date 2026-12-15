package com.boratreino.feature.routines

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boratreino.core.data.HistoryRepository
import com.boratreino.core.data.MachineRepository
import com.boratreino.core.data.RoutineRepository
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.Routine
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.model.RoutineSheetRules
import com.boratreino.core.model.WorkoutSet
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One exercise line of the Ficha tab: its target and what was done last time (any routine). */
internal data class SheetExercise(
    val machine: Machine,
    val item: RoutineItem,
    val lastSets: List<WorkoutSet> = emptyList(),
)

/** One machine inside a history block. [recordSetIds] are the sets of it that set a record. */
internal data class SheetHistoryMachine(
    val machine: Machine,
    val sets: List<WorkoutSet>,
    val recordSetIds: Set<Long> = emptySet(),
)

/** One finished session of the routine. The meta figures are null when they cannot be worked out. */
internal data class SheetHistoryBlock(
    val sessionId: Long,
    val date: LocalDate,
    val minutes: Int?,
    val setCount: Int,
    val tonnes: Double?,
    val machines: List<SheetHistoryMachine>,
)

/** What the routine sheet shows. [missing] turns true when the routine does not exist (any more). */
internal data class RoutineSheetUiState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val routine: Routine? = null,
    val exercises: List<SheetExercise> = emptyList(),
    /** Planned sets per non-cardio muscle group, most first. */
    val groupSets: List<Pair<MuscleGroup, Int>> = emptyList(),
    val history: List<SheetHistoryBlock> = emptyList(),
    /** The newest session's date, for the "last:" part of the subtitle. */
    val lastDate: LocalDate? = null,
)

/** The routine sheet: its exercises with last time's sets, and the sessions done with it. Read only. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RoutineSheetViewModel @Inject constructor(
    routines: RoutineRepository,
    machines: MachineRepository,
    history: HistoryRepository,
    savedState: SavedStateHandle,
    private val clock: Clock,
) : ViewModel() {
    private val routineId: Long = savedState.get<Long>(ROUTINE_ID_ARG) ?: NEW_ROUTINE

    private val routine = routines.observeRoutine(routineId)

    private val lastSets = routine
        .map { found -> found?.items?.map { it.machineId }?.toSet().orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { ids -> history.observeLastSets(ids) }

    internal val uiState: StateFlow<RoutineSheetUiState> = combine(
        routine,
        machines.observeMachines(includeArchived = true),
        history.observeRoutineHistory(routineId),
        lastSets,
    ) { found, all, entries, last ->
        if (found == null) {
            RoutineSheetUiState(loading = false, missing = true)
        } else {
            val known = all.associateBy { it.id }
            val exercises = found.items.sortedBy { it.position }.mapNotNull { item ->
                known[item.machineId]?.let { SheetExercise(it, item, last[item.machineId].orEmpty()) }
            }
            val blocks = entries.map { entry ->
                val detail = entry.detail
                SheetHistoryBlock(
                    sessionId = detail.session.id,
                    date = detail.session.startedAt.atZone(clock.zone).toLocalDate(),
                    minutes = RoutineSheetRules.minutes(detail),
                    setCount = RoutineSheetRules.workingSetCount(detail),
                    tonnes = RoutineSheetRules.tonnes(detail),
                    machines = detail.machines
                        .filter { it.sets.isNotEmpty() }
                        .map { SheetHistoryMachine(it.machine, it.sets.sortedBy { s -> s.position }, entry.recordSetIds) },
                )
            }
            RoutineSheetUiState(
                loading = false,
                routine = found.routine,
                exercises = exercises,
                groupSets = RoutineSheetRules.plannedSetsByGroup(
                    exercises.map { Triple(it.item, it.machine.kind, it.machine.muscleGroup) },
                ),
                history = blocks,
                lastDate = RoutineSheetRules.lastDate(blocks.map { it.date }),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RoutineSheetUiState())

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
