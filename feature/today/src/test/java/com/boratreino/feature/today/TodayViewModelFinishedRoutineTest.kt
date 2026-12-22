package com.boratreino.feature.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MachineLog
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.OpenSession
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.model.RoutinePlanWithRoutines
import com.boratreino.core.model.RoutineWithItems
import com.boratreino.core.model.ScheduleMode
import com.boratreino.core.model.TodayPlan
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.notify.RestTimerState
import com.boratreino.core.testing.StubMachineRepository
import com.boratreino.core.testing.StubMeasurementRepository
import com.boratreino.core.testing.StubRoutineRepository
import com.boratreino.core.testing.StubTrainingRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** With no session open, a routine finished today still shows its machines as done, from the plan's finished counts. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TodayViewModelFinishedRoutineTest {
    private val sample = TodaySamples

    private val spinning = Machine(91L, "Spinning", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, null, null, false)
    private val spinningItem = RoutineItem(sample.routineB.id, spinning.id, 0, 3, 8, 12)

    private class Training : StubTrainingRepository() {
        val plan = MutableStateFlow(
            TodayPlan(ScheduleMode.IN_TURN, emptyList(), null, RoutineChoice.Suggested, null, restDay = false),
        )
        val open = MutableStateFlow<OpenSession?>(null)

        override fun observeOpenSession(): Flow<OpenSession?> = open
        override fun observeTodayPlan(): Flow<TodayPlan> = plan
        override fun observeMachineLog(machineId: Long): Flow<MachineLog?> = emptyFlow()
    }

    private class Machines(private val all: List<Machine>) : StubMachineRepository(all) {
        override suspend fun delete(machineId: Long): Boolean = true
    }

    private class Routines : StubRoutineRepository() {
        override fun observePlan(): Flow<RoutinePlanWithRoutines> = emptyFlow()
    }

    private class Rest : RestTimer {
        override val state: StateFlow<RestTimerState> = MutableStateFlow(RestTimerState())
        override val finished: SharedFlow<Unit> = MutableSharedFlow()
        override fun start(seconds: Int, machineId: Long?) = Unit
        override fun extend(seconds: Int) = Unit
        override fun skip() = Unit
    }

    private lateinit var training: Training
    private lateinit var viewModel: TodayViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        training = Training()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** Routine B, a routine of one cardio item, is active; no session is open; [finished] is the plan's finished counts. */
    private fun TestScope.start(finished: Map<Long, Int>) {
        training.plan.value = TodayPlan(
            mode = ScheduleMode.IN_TURN,
            routines = listOf(sample.routineA, sample.routineB, sample.routineC),
            suggested = sample.routineB,
            choice = RoutineChoice.Suggested,
            active = RoutineWithItems(sample.routineB, listOf(spinningItem)),
            restDay = false,
            finishedToday = finished,
        )
        training.open.value = null
        viewModel = TodayViewModel(
            training,
            Machines(listOf(spinning)),
            Routines(),
            Rest(),
            FakeHistory(),
            FakeBodySettings(),
            StubMeasurementRepository(),
            TodayTestClock,
        )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private val state get() = viewModel.state.value

    @Test
    fun `a routine finished today with no open session shows its one cardio row as done`() = runTest {
        start(finished = mapOf(spinning.id to 1))

        val row = requireNotNull(state.routines).machines.single()
        assertEquals(spinning.id, row.machine.id)
        assertEquals(1, row.setCount)
        assertTrue(row.done)
    }

    @Test
    fun `the routine's done count is one of one when it finished today`() = runTest {
        start(finished = mapOf(spinning.id to 1))

        val machines = requireNotNull(state.routines).machines
        assertEquals(1, machines.size)
        assertEquals(1, machines.count { it.done })
        assertNull(state.session)
    }

    @Test
    fun `the hero offers another workout when the routine finished today and no session is open`() = runTest {
        start(finished = mapOf(spinning.id to 1))

        assertEquals(HeroAction.ANOTHER, state.heroPrimary)
    }

    @Test
    fun `without a finished count the routine's cardio row is not done`() = runTest {
        start(finished = emptyMap())

        val row = requireNotNull(state.routines).machines.single()
        assertEquals(0, row.setCount)
        assertFalse(row.done)
    }
}
