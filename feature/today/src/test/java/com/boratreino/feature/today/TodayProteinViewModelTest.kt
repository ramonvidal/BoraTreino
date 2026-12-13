package com.boratreino.feature.today

import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.DayKind
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutinePlanWithRoutines
import com.boratreino.core.model.ScheduleMode
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.OpenSession
import com.boratreino.core.model.Sex
import com.boratreino.core.model.TodayPlan
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.notify.RestTimerState
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The protein target on Today's energy line: it comes with the estimate and goes with it. Male, 180 cm, 80 kg.
 * Without tape measurements the target is for body weight (1.6 g a kilo, 130 g); with waist and neck it is for lean
 * mass (85 cm and 38 cm give 67.08 kg lean, 2.0 g a kilo, 135 g).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TodayProteinViewModelTest {
    private val today = LocalDate.of(2026, 11, 5)
    private val profile = BodyProfile(Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0)

    private class ProteinTraining : StubTrainingRepository() {
        override fun observeOpenSession(): Flow<OpenSession?> = flowOf(null)
        override fun observeTodayPlan(): Flow<TodayPlan> = flowOf(
            TodayPlan(ScheduleMode.IN_TURN, emptyList(), null, RoutineChoice.Suggested, null, restDay = false),
        )
    }

    private class ProteinRoutines : StubRoutineRepository() {
        override fun observePlan(): Flow<RoutinePlanWithRoutines> = emptyFlow()
    }

    private class ProteinRest : RestTimer {
        override val state: StateFlow<RestTimerState> = MutableStateFlow(RestTimerState())
        override val finished: SharedFlow<Unit> = MutableSharedFlow()
        override fun start(seconds: Int, machineId: Long?) = Unit
        override fun extend(seconds: Int) = Unit
        override fun skip() = Unit
    }

    private class TapeMeasurements(private val all: List<BodyMeasurement>) : StubMeasurementRepository() {
        override fun observeAll(): Flow<List<BodyMeasurement>> = flowOf(all)
    }

    private lateinit var body: FakeBodySettings
    private lateinit var viewModel: TodayViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        body = FakeBodySettings()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.start(measurements: List<BodyMeasurement> = emptyList()) {
        viewModel = TodayViewModel(
            ProteinTraining(),
            StubMachineRepository(emptyList()),
            ProteinRoutines(),
            ProteinRest(),
            FakeHistory(),
            body,
            TapeMeasurements(measurements),
            TodayTestClock,
        )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private val energy get() = viewModel.state.value.energy

    private fun tape(type: MeasurementType, cm: Double) =
        BodyMeasurement(id = type.ordinal.toLong(), date = today.minusDays(1), type = type, valueCm = cm)

    @Test
    fun `with the estimate shown the energy line carries the protein target from body weight`() = runTest {
        body.profileFlow.value = profile
        start()

        assertEquals(130, energy?.proteinGrams)
        assertEquals(DayKind.REST, energy?.kind)
    }

    @Test
    fun `with waist and neck measured the protein target is for lean mass`() = runTest {
        body.profileFlow.value = profile
        start(listOf(tape(MeasurementType.WAIST, 85.0), tape(MeasurementType.NECK, 38.0)))

        assertEquals(135, energy?.proteinGrams)
    }

    @Test
    fun `with the estimate switched off there is no energy line and so no protein target`() = runTest {
        body.profileFlow.value = profile
        body.showFlow.value = false
        start()

        assertNull(energy)
    }

    @Test
    fun `without a profile there is no protein target`() = runTest {
        start()

        assertNull(energy)
    }
}
