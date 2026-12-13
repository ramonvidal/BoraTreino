package com.boratreino.feature.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.CardioDraft
import com.boratreino.core.model.CardioRules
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
import com.boratreino.core.model.Session
import com.boratreino.core.model.SessionMachine
import com.boratreino.core.model.SetType
import com.boratreino.core.model.TodayPlan
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.notify.RestTimerState
import com.boratreino.core.testing.StubMachineRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant

/** A cardio row on the Today routine card is done after one entry; a strength row next to it still needs its sets. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TodayCardioRowTest {
    private val sample = TodaySamples
    private val at = Instant.parse("2026-12-04T18:05:00Z")

    private val treadmill = Machine(90L, "Treadmill", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, null, null, false)
    private val legPress = sample.legPress

    /** The cardio item still stores three sets, as every new routine item does. */
    private val treadmillItem = RoutineItem(sample.routineB.id, treadmill.id, 0, 3, 8, 12)
    private val legItem = RoutineItem(sample.routineB.id, legPress.id, 1, 3, 8, 12)

    private fun workingSet(id: Long, machineId: Long, position: Int) =
        WorkoutSet(id, 1L, machineId, position, 50.0, 10, null, null, null, at, SetType.NORMAL)

    private fun cardioSet(id: Long, position: Int) =
        CardioRules.toSet(id, 1L, treadmill.id, position, CardioDraft(20, 100, 0), at)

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
        override fun observeRoutine(id: Long): Flow<RoutineWithItems?> = emptyFlow()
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

    private fun TestScope.open(vararg entries: SessionMachine) {
        training.plan.value = TodayPlan(
            mode = ScheduleMode.IN_TURN,
            routines = listOf(sample.routineA, sample.routineB, sample.routineC),
            suggested = sample.routineB,
            choice = RoutineChoice.Suggested,
            active = RoutineWithItems(sample.routineB, listOf(treadmillItem, legItem)),
            restDay = false,
        )
        training.open.value = OpenSession(Session(1L, at, null, sample.routineB.id, null), entries.toList())
        viewModel = TodayViewModel(
            training,
            Machines(listOf(treadmill, legPress)),
            Routines(),
            Rest(),
            FakeHistory(),
            FakeBodySettings(),
            com.boratreino.core.testing.StubMeasurementRepository(),
            TodayTestClock,
        )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private fun row(machineId: Long) = viewModel.state.value.routines!!.machines.first { it.machine.id == machineId }

    @Test
    fun `a cardio row is not done before its entry`() = runTest {
        open()

        assertEquals(0, row(treadmill.id).setCount)
        assertFalse(row(treadmill.id).done)
    }

    @Test
    fun `a cardio row is done after one entry even though its stored target is three`() = runTest {
        open(SessionMachine(treadmill, listOf(cardioSet(1L, 0))))

        assertEquals(1, row(treadmill.id).setCount)
        assertTrue(row(treadmill.id).done)
    }

    @Test
    fun `a strength row next to a done cardio row still needs its working sets`() = runTest {
        open(
            SessionMachine(treadmill, listOf(cardioSet(1L, 0))),
            SessionMachine(legPress, listOf(workingSet(2L, legPress.id, 0), workingSet(3L, legPress.id, 1))),
        )

        assertTrue(row(treadmill.id).done)
        assertEquals(2, row(legPress.id).setCount)
        assertFalse(row(legPress.id).done)
    }
}
