package com.boratreino.feature.today

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boratreino.core.data.RoutineRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val OFFER_SHOWN = "offerShown"

/**
 * The machine screen's "Added for today" offer. The picker adds a machine for today only and opens it with the id of
 * the routine it could join in the route ([OFFER_ROUTINE_ARG]); the screen shows a snackbar once, with the action
 * "Add to routine", which this view model carries out. Nothing here touches the logging path.
 */
@HiltViewModel
class AddedTodayViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val routines: RoutineRepository,
) : ViewModel() {
    private val machineId: Long? = savedStateHandle.get<Long>(MACHINE_ID_ARG)
    private val routineId: Long? = savedStateHandle.get<Long>(OFFER_ROUTINE_ARG)?.takeIf { it != NO_OFFER }

    /** True the first time it is asked on a screen that carries an offer (a rotation or a return does not show it again). */
    internal fun takeOffer(): Boolean {
        if (machineId == null || routineId == null) return false
        if (savedStateHandle.get<Boolean>(OFFER_SHOWN) == true) return false
        savedStateHandle[OFFER_SHOWN] = true
        return true
    }

    /** The snackbar's action: puts the machine into the routine for good. */
    internal fun addToRoutine() {
        val machine = machineId ?: return
        val routine = routineId ?: return
        viewModelScope.launch {
            try {
                routines.addMachine(routine, machine)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The machine stays added for today; the routine just stays as it was.
            }
        }
    }
}
