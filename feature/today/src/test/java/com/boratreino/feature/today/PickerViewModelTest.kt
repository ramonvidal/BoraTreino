package com.boratreino.feature.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.data.MachineRepository
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.OpenSession
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutineWithItems
import com.boratreino.core.model.ScheduleMode
import com.boratreino.core.model.Session
import com.boratreino.core.model.SessionMachine
import com.boratreino.core.model.StarterMachine
import com.boratreino.core.model.TodayPlan
import com.boratreino.core.testing.StubMachineRepository
import com.boratreino.core.testing.StubTrainingRepository
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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

/** The picker's search, its Cardio group and the "Add to routine" offer for a machine chosen for today. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PickerViewModelTest {
    private val sample = TodaySamples
    private val at = Instant.parse("2026-11-05T10:05:00Z")

    private fun machine(id: Long, name: String, group: MuscleGroup, kind: MachineKind) =
        Machine(id, name, group, kind, 2.5, null, null, false)

    private val spinning = machine(31, "Spinning", MuscleGroup.CARDIO, MachineKind.CARDIO)
    private val triceps = machine(32, "Tríceps pulley", MuscleGroup.ARMS, MachineKind.WEIGHT_REPS)
    private val owned = listOf(sample.legPress, sample.legExtension, triceps, spinning)

    private val treadmill = StarterMachine("Treadmill", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, "Esteira")
    private val squat = StarterMachine("Squat", MuscleGroup.LEGS, MachineKind.WEIGHT_REPS, 2.5, "Agachamento")

    private class PickerMachines(
        private val all: List<Machine>,
        private val recent: List<Machine>,
        private val starters: List<StarterMachine>,
    ) : StubMachineRepository(all) {
        override fun observeRecentMachines(limit: Int): Flow<List<Machine>> = flowOf(recent)
        override fun observeStartersNotAdded(): Flow<List<StarterMachine>> = flowOf(starters)
    }

    private class PickerTraining : StubTrainingRepository() {
        val plan = MutableStateFlow(NO_ROUTINE_PLAN)
        val open = MutableStateFlow<OpenSession?>(null)
        var failing = false

        override fun observeTodayPlan(): Flow<TodayPlan> = if (failing) throw IllegalStateException("db") else plan
        override fun observeOpenSession(): Flow<OpenSession?> = open
    }

    private lateinit var training: PickerTraining

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        training = PickerTraining()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newViewModel(
        machines: MachineRepository = PickerMachines(owned, listOf(sample.legPress), listOf(treadmill, squat)),
    ) = PickerViewModel(machines, training)

    private fun TestScope.start(viewModel: PickerViewModel): PickerViewModel {
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    // State and search

    @Test
    fun `without a query everything is shown`() = runTest {
        val vm = start(newViewModel())

        val state = vm.state.value
        assertTrue(state.loaded)
        assertEquals("", state.query)
        assertEquals(listOf(sample.legPress), state.recent)
        assertEquals(listOf(spinning), state.cardio)
        assertEquals(listOf(treadmill), state.cardioStarters)
    }

    @Test
    fun `the cardio list holds the cardio machines and other groups hold none`() = runTest {
        val state = start(newViewModel()).state.value

        assertEquals(listOf(spinning), state.cardio)
        assertFalse(state.groups.flatMap { it.machines }.any { it.kind == MachineKind.CARDIO })
        assertFalse(state.starterGroups.flatMap { it.starters }.any { it.kind == MachineKind.CARDIO })
    }

    @Test
    fun `a recent cardio machine is in the Cardio group`() = runTest {
        val vm = start(newViewModel(PickerMachines(owned, listOf(spinning, sample.legPress), emptyList())))

        assertEquals(listOf(spinning), vm.state.value.cardio)
    }

    @Test
    fun `the machines already in Recent are not repeated in their group`() = runTest {
        val state = start(newViewModel()).state.value

        val grouped = state.groups.flatMap { it.machines }
        assertFalse(sample.legPress in grouped)
        assertTrue(sample.legExtension in grouped)
    }

    @Test
    fun `setQuery filters the own machines`() = runTest {
        val vm = start(newViewModel())

        vm.setQuery("spin")

        val state = vm.state.value
        assertEquals("spin", state.query)
        assertEquals(listOf(spinning), state.cardio)
        assertEquals(emptyList<Machine>(), state.recent)
        assertEquals(emptyList<MachineGroup>(), state.groups)
    }

    @Test
    fun `setQuery ignores accents`() = runTest {
        val vm = start(newViewModel())

        vm.setQuery("triceps")

        assertEquals(listOf(triceps), vm.state.value.groups.flatMap { it.machines })
    }

    @Test
    fun `setQuery filters the library machines in both languages`() = runTest {
        val vm = start(newViewModel(PickerMachines(owned, emptyList(), listOf(treadmill, squat))))

        vm.setQuery("esteira")
        assertEquals(listOf(treadmill), vm.state.value.cardioStarters)

        vm.setQuery("squat")
        assertEquals(listOf(squat), vm.state.value.starterGroups.flatMap { it.starters })
        assertEquals(emptyList<StarterMachine>(), vm.state.value.cardioStarters)
    }

    @Test
    fun `a query opens More exercises`() = runTest {
        val vm = start(newViewModel())
        assertFalse(vm.state.value.moreExpanded)

        vm.setQuery("squat")

        assertTrue(vm.state.value.moreExpanded)
    }

    @Test
    fun `clearing the query brings everything back`() = runTest {
        val vm = start(newViewModel())
        vm.setQuery("spin")

        vm.setQuery("")

        assertEquals(listOf(spinning), vm.state.value.cardio)
        assertEquals(listOf(sample.legPress), vm.state.value.recent)
    }

    // routineToOffer

    private fun activeRoutine() = TodayPlan(
        mode = ScheduleMode.IN_TURN,
        routines = listOf(sample.routineB),
        suggested = sample.routineB,
        choice = RoutineChoice.Suggested,
        active = RoutineWithItems(sample.routineB, sample.routineBItems),
        restDay = false,
    )

    @Test
    fun `routineToOffer gives the routine id for a machine that is not in the routine`() = runTest {
        training.plan.value = activeRoutine()

        assertEquals(sample.routineB.id, newViewModel().routineToOffer(sample.seatedRow.id))
    }

    @Test
    fun `routineToOffer is null for a machine already in the routine`() = runTest {
        training.plan.value = activeRoutine()

        assertNull(newViewModel().routineToOffer(sample.legPress.id))
    }

    @Test
    fun `routineToOffer is null without a routine`() = runTest {
        assertNull(newViewModel().routineToOffer(sample.seatedRow.id))
    }

    @Test
    fun `routineToOffer is null for a machine skipped from the routine today`() = runTest {
        training.plan.value = activeRoutine().copy(skipped = setOf(sample.seatedRow.id))

        assertNull(newViewModel().routineToOffer(sample.seatedRow.id))
    }

    @Test
    fun `routineToOffer is null for a machine already in the open session`() = runTest {
        training.plan.value = activeRoutine()
        training.open.value = OpenSession(
            Session(id = 1L, startedAt = at, endedAt = null, routineId = sample.routineB.id, note = null),
            listOf(SessionMachine(sample.seatedRow, listOf(sample.set(1L, sample.seatedRow, 0, 40.0, 10, at)))),
        )

        assertNull(newViewModel().routineToOffer(sample.seatedRow.id))
    }

    @Test
    fun `routineToOffer is null when the plan cannot be read`() = runTest {
        training.failing = true

        assertNull(newViewModel().routineToOffer(sample.seatedRow.id))
    }
}
