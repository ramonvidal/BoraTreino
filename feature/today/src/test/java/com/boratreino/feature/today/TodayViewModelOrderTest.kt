package com.boratreino.feature.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Machine
import com.boratreino.core.model.OpenSession
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutineWithItems
import com.boratreino.core.model.ScheduleMode
import com.boratreino.core.model.Session
import com.boratreino.core.model.SessionMachine
import com.boratreino.core.model.TodayOrder
import com.boratreino.core.model.TodayPlan
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.notify.RestTimerState
import com.boratreino.core.testing.StubMachineRepository
import com.boratreino.core.testing.StubMeasurementRepository
import com.boratreino.core.testing.StubRoutineRepository
import com.boratreino.core.testing.StubTodayOrderSettings
import com.boratreino.core.testing.StubTrainingRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Today's rows follow the order the owner dragged them into, for today only (clock: 2026-11-05). The routine's own
 * order is untouched, the "next exercise" follows the shown order, and edit mode ignores the order.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TodayViewModelOrderTest {
    private val sample = TodaySamples
    private val today = LocalDate.of(2026, 11, 5)
    private val at = Instant.parse("2026-11-05T10:05:00Z")

    // Routine B: leg press (1), leg extension (2), lat pulldown (3), chest press (6).
    private val routineMachines = listOf(sample.legPress, sample.legExtension, sample.latPulldown, sample.chestPress)

    private class OrderTraining : StubTrainingRepository() {
        val plan = MutableStateFlow(TodayPlan(ScheduleMode.IN_TURN, emptyList(), null, RoutineChoice.Suggested, null, restDay = false))
        val open = MutableStateFlow<OpenSession?>(null)

        override fun observeOpenSession(): Flow<OpenSession?> = open
        override fun observeTodayPlan(): Flow<TodayPlan> = plan
    }

    private class OrderRoutines : StubRoutineRepository() {
        override fun observePlan() = emptyFlow<com.boratreino.core.model.RoutinePlanWithRoutines>()
        override fun observeRoutine(id: Long) = emptyFlow<RoutineWithItems?>()
        override fun observePlanned() = emptyFlow<List<com.boratreino.core.model.PlannedWorkout>>()
    }

    private class OrderRest : RestTimer {
        override val state: StateFlow<RestTimerState> = MutableStateFlow(RestTimerState())
        override val finished: SharedFlow<Unit> = MutableSharedFlow()
        override fun start(seconds: Int, machineId: Long?) = Unit
        override fun extend(seconds: Int) = Unit
        override fun skip() = Unit
    }

    private lateinit var training: OrderTraining
    private lateinit var viewModel: TodayViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        training = OrderTraining()
        training.plan.value = TodayPlan(
            mode = ScheduleMode.IN_TURN,
            routines = listOf(sample.routineA, sample.routineB, sample.routineC),
            suggested = sample.routineB,
            choice = RoutineChoice.Suggested,
            active = RoutineWithItems(sample.routineB, sample.routineBItems),
            restDay = false,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.start(order: TodayOrder?, extraMachines: List<Machine> = emptyList()) {
        viewModel = TodayViewModel(
            training,
            StubMachineRepository(routineMachines + extraMachines),
            OrderRoutines(),
            OrderRest(),
            FakeHistory(),
            FakeBodySettings(),
            StubMeasurementRepository(),
            TodayTestClock,
            StubTodayOrderSettings(order),
        )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private val state get() = viewModel.state.value
    private val rowIds get() = requireNotNull(state.routines).machines.map { it.machine.id }

    private fun openWith(vararg machines: SessionMachine) {
        training.open.value = OpenSession(
            Session(id = 1L, startedAt = at, endedAt = null, routineId = sample.routineB.id, note = null),
            machines.toList(),
        )
    }

    private fun threeSets(machine: Machine) =
        SessionMachine(machine, (0 until 3).map { sample.set(machine.id * 100L + it, machine, it, 100.0, 10, at) })

    @Test
    fun `without an order the rows follow the routine`() = runTest {
        start(null)

        assertEquals(listOf(1L, 2L, 3L, 6L), rowIds)
    }

    @Test
    fun `the rows follow an order stored for today`() = runTest {
        start(TodayOrder(today, listOf(6L, 3L, 1L, 2L)))

        assertEquals(listOf(6L, 3L, 1L, 2L), rowIds)
    }

    @Test
    fun `a partial order puts its rows first`() = runTest {
        start(TodayOrder(today, listOf(3L)))

        assertEquals(listOf(3L, 1L, 2L, 6L), rowIds)
    }

    @Test
    fun `an order stored for another day is ignored`() = runTest {
        start(TodayOrder(today.minusDays(1), listOf(6L, 3L, 1L, 2L)))

        assertEquals(listOf(1L, 2L, 3L, 6L), rowIds)
    }

    @Test
    fun `stored ids that are not in the routine are dropped`() = runTest {
        start(TodayOrder(today, listOf(99L, 6L, 98L)))

        assertEquals(listOf(6L, 1L, 2L, 3L), rowIds)
    }

    @Test
    fun `the first row not done in the shown order is the highlighted one`() = runTest {
        start(TodayOrder(today, listOf(6L, 3L, 1L, 2L)))

        val rows = requireNotNull(state.routines).machines
        assertEquals(listOf(true, false, false, false), rows.map { it.highlighted })
    }

    @Test
    fun `the next exercise follows the shown order`() = runTest {
        start(TodayOrder(today, listOf(6L, 3L, 1L, 2L)))

        assertEquals(6L, state.nextExerciseId)
        assertEquals(HeroAction.START, state.heroPrimary)
    }

    @Test
    fun `the next exercise skips the done ones in the shown order`() = runTest {
        openWith(threeSets(sample.chestPress))
        start(TodayOrder(today, listOf(6L, 3L, 1L, 2L)))

        assertEquals(3L, state.nextExerciseId)
        assertEquals(HeroAction.CONTINUE, state.heroPrimary)
    }

    @Test
    fun `the next exercise without an order is the first of the routine`() = runTest {
        start(null)

        assertEquals(1L, state.nextExerciseId)
    }

    @Test
    fun `the extras of the session follow the order too`() = runTest {
        openWith(
            SessionMachine(sample.seatedRow, listOf(sample.set(1L, sample.seatedRow, 0, 40.0, 10, at))),
            SessionMachine(sample.pullUps, listOf(sample.set(2L, sample.pullUps, 0, 0.0, 8, at))),
        )
        start(TodayOrder(today, listOf(1L, 2L, 3L, 6L, 5L, 4L)), extraMachines = listOf(sample.seatedRow, sample.pullUps))

        assertEquals(listOf(5L, 4L), requireNotNull(state.routines).alsoThisSession.map { it.machine.id })
    }

    @Test
    fun `edit mode ignores the order and shows the routine's own`() = runTest {
        start(TodayOrder(today, listOf(6L, 3L, 1L, 2L)))

        viewModel.startEditing()
        runCurrent()

        assertEquals(listOf(1L, 2L, 3L, 6L), rowIds)
    }

    @Test
    fun `leaving edit mode brings the order back`() = runTest {
        start(TodayOrder(today, listOf(6L, 3L, 1L, 2L)))
        viewModel.startEditing()
        runCurrent()

        viewModel.finishEditing()
        runCurrent()

        assertEquals(listOf(6L, 3L, 1L, 2L), rowIds)
    }

    @Test
    fun `without an active routine there is no next exercise`() = runTest {
        training.plan.value = training.plan.value.copy(active = null, choice = RoutineChoice.Free)
        start(TodayOrder(today, listOf(6L)))

        assertNull(state.nextExerciseId)
    }
}
