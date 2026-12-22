package com.boratreino.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boratreino.core.data.MachineRepository
import com.boratreino.core.data.TrainingRepository
import com.boratreino.core.model.RoutineEditRules
import com.boratreino.core.settings.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.StarterMachine
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal data class MachineGroup(val group: MuscleGroup, val machines: List<Machine>)

internal data class StarterGroup(val group: MuscleGroup, val starters: List<StarterMachine>)

/**
 * [query] is the search text. [recent] up to 8, then [cardio] (every cardio machine, the owner's own first, then the
 * library ones in [cardioStarters]), then [groups] (the other machines by muscle group), then the [starterGroups]
 * under "More machines", folded unless [moreExpanded] (a search opens it). Everything is filtered by [query].
 */
internal data class PickerUiState(
    val loaded: Boolean = false,
    val query: String = "",
    val recent: List<Machine> = emptyList(),
    val cardio: List<Machine> = emptyList(),
    val cardioStarters: List<StarterMachine> = emptyList(),
    val groups: List<MachineGroup> = emptyList(),
    val starterGroups: List<StarterGroup> = emptyList(),
    val moreExpanded: Boolean = false,
    /** True when starter names are shown in Portuguese. */
    val portuguese: Boolean = false,
)

private const val RECENT_LIMIT = 8

@HiltViewModel
class PickerViewModel @Inject constructor(
    private val machines: MachineRepository,
    private val training: TrainingRepository,
) : ViewModel() {

    private val portuguese: Boolean get() = AppLanguage.current() == AppLanguage.BAIANES

    /** The search text. */
    private val query = MutableStateFlow("")

    /** The user's choice for the "More machines" fold; null = open only while there are no machines of their own. */
    private val moreOverride = MutableStateFlow<Boolean?>(null)

    internal val state: StateFlow<PickerUiState> = combine(
        machines.observeMachines(),
        machines.observeRecentMachines(RECENT_LIMIT),
        machines.observeStartersNotAdded(),
        moreOverride,
        query,
    ) { all, recent, starters, override, text ->
        val recentIds = recent.map { it.id }.toSet()
        val others = all.filter { it.id !in recentIds && it.kind != MachineKind.CARDIO }
        val searching = text.isNotBlank()
        PickerUiState(
            loaded = true,
            query = text,
            recent = filterMachinesByName(recent, text),
            cardio = filterMachinesByName(all.filter { it.kind == MachineKind.CARDIO }, text),
            cardioStarters = filterStartersByName(starters.filter { it.kind == MachineKind.CARDIO }, text),
            groups = MuscleGroup.entries.mapNotNull { g ->
                filterMachinesByName(others.filter { it.muscleGroup == g }, text).takeIf { it.isNotEmpty() }?.let { MachineGroup(g, it) }
            },
            starterGroups = MuscleGroup.entries.mapNotNull { g ->
                filterStartersByName(starters.filter { it.muscleGroup == g && it.kind != MachineKind.CARDIO }, text)
                    .takeIf { it.isNotEmpty() }?.let { StarterGroup(g, it) }
            },
            moreExpanded = override ?: (all.isEmpty() || searching),
            portuguese = portuguese,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PickerUiState())

    internal fun setQuery(text: String) {
        query.value = text
    }

    internal fun toggleMore() {
        moreOverride.value = !state.value.moreExpanded
    }

    /** Adds the starter machine (or unarchives the one with its name) and returns its id. */
    internal suspend fun addStarter(starter: StarterMachine): Long = machines.addStarter(starter, portuguese)

    /**
     * A machine was chosen. It opens at once and is added for today only; this returns the id of the active routine
     * when the screen should then offer "Add to routine" (the machine is not in that routine, was not skipped from
     * it and is not in the session yet), else null. A Free training never offers.
     */
    internal suspend fun routineToOffer(machineId: Long): Long? {
        try {
            val plan = training.observeTodayPlan().first()
            val active = plan.active ?: return null
            if (!RoutineEditRules.shouldOfferAdding(active, plan.skipped, machineId)) return null
            val inSession = training.observeOpenSession().first()?.machines.orEmpty().any { it.machine.id == machineId }
            if (inSession) return null
            return active.routine.id
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The offer is a courtesy; never block opening the machine.
            return null
        }
    }
}
