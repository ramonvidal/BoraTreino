package com.boratreino.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boratreino.core.data.RoutineRepository
import com.boratreino.core.model.TodayOrder
import com.boratreino.core.settings.TodayOrderSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** What the screen tells the owner after an order was dragged. */
internal sealed interface OrderEvent {
    /**
     * Today's exercises were dragged into a new order. [routineId] is the active routine when its own rows moved
     * (the screen then offers "Save to routine" with [machineIds], the routine rows in their new order); null when
     * only the extras moved.
     */
    data class Changed(val routineId: Long?, val machineIds: List<Long>) : OrderEvent

    data object Failed : OrderEvent
}

/** The whole order to store when one list of Today ([moved]) was reordered; the other list keeps its order. */
internal fun wholeOrder(routines: RoutineUi, moved: List<Long>): List<Long> {
    val routineIds = routines.machines.map { it.machine.id }
    val alsoIds = routines.alsoThisSession.map { it.machine.id }
    return if (routineIds.containsAll(moved)) moved + alsoIds else routineIds + moved
}

/**
 * Drag and drop on Today. The order is kept for today only ([TodayOrderSettings]); the routine itself changes only
 * when the owner taps "Save to routine". Nothing here touches the logging path.
 */
@HiltViewModel
class TodayOrderViewModel @Inject constructor(
    private val settings: TodayOrderSettings,
    private val routines: RoutineRepository,
    private val clock: Clock,
) : ViewModel() {
    private val eventChannel = Channel<OrderEvent>(Channel.BUFFERED)
    internal val events: Flow<OrderEvent> = eventChannel.receiveAsFlow()

    /**
     * [machineIds] is the new order of one list of [shown]: the routine rows or the "Also in this workout" extras.
     * The whole order is stored for today and [OrderEvent.Changed] follows.
     */
    internal fun reorder(shown: RoutineUi?, machineIds: List<Long>) {
        if (shown == null || machineIds.isEmpty()) return
        val inRoutine = shown.machines.map { it.machine.id }.containsAll(machineIds)
        val order = TodayOrder(LocalDate.now(clock), wholeOrder(shown, machineIds))
        launchSafely {
            settings.setOrder(order)
            eventChannel.send(
                OrderEvent.Changed(
                    routineId = shown.activeId.takeIf { inRoutine },
                    machineIds = machineIds.takeIf { inRoutine }.orEmpty(),
                ),
            )
        }
    }

    /** The snackbar's "Save to routine": writes the dragged order of the routine rows into the routine itself. */
    internal fun saveToRoutine(routineId: Long, machineIds: List<Long>) =
        launchSafely { routines.reorder(routineId, machineIds) }

    private fun launchSafely(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                eventChannel.send(OrderEvent.Failed)
            }
        }
    }
}
