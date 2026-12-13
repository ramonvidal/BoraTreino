package com.boratreino.feature.calendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.Session
import com.boratreino.core.model.SessionDetail
import com.boratreino.core.model.SessionMachine
import com.boratreino.core.model.SetType
import com.boratreino.core.model.Sex
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.testing.TestClock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** The selected day's training calories in the Calendar: gross and net, strength and cardio, from the spec. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class CalendarViewModelTrainingTest {
    private val clock = TestClock(Instant.parse("2026-11-05T12:00:00Z"))
    private val profile = BodyProfile(Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0)
    private val trainedDate = LocalDate.of(2026, 11, 3)

    private val legPress = Machine(1L, "Leg press", MuscleGroup.LEGS, MachineKind.WEIGHT_REPS, 5.0, null, null, archived = false)
    private val bike = Machine(9L, "Bike", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, null, null, archived = false)
    private val session = Session(
        id = 10L,
        startedAt = Instant.parse("2026-11-03T18:00:00Z"),
        endedAt = Instant.parse("2026-11-03T19:00:00Z"),
        routineId = null,
        note = null,
    )
    private val weightSets = listOf(
        WorkoutSet(1L, 10L, 1L, 0, 100.0, 10, null, null, null, Instant.parse("2026-11-03T18:10:00Z")),
        WorkoutSet(2L, 10L, 1L, 1, 100.0, 10, null, null, null, Instant.parse("2026-11-03T18:15:00Z")),
    )
    private val weightsOnly = SessionDetail(session, null, listOf(SessionMachine(legPress, weightSets)))

    /** A 60 min bike of 150 kcal, logged when it ended at 19:00, so it began at 18:00 with the weights. */
    private val bikeSet = WorkoutSet(3L, 10L, 9L, 2, null, null, 3600, 150, null, Instant.parse("2026-11-03T19:00:00Z"))
    private val withCardio = SessionDetail(
        session,
        null,
        listOf(SessionMachine(legPress, weightSets), SessionMachine(bike, listOf(bikeSet))),
    )

    private lateinit var history: EnergyHistory
    private lateinit var body: FakeBodySettings
    private lateinit var viewModel: CalendarViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        history = EnergyHistory()
        body = FakeBodySettings()
        body.profileFlow.value = profile
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.start() {
        viewModel = CalendarViewModel(history, PlanRoutines(), FakeTrainingSettings(), body, clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private val training get() = viewModel.state.value.training

    @Test
    fun `a day with working sets shows its gross and net burn`() = runTest {
        history.days.value = mapOf(trainedDate to listOf(weightsOnly))
        start()
        viewModel.selectDay(trainedDate)
        runCurrent()

        // Gross 4 * 80 * 1 h = 320. Net 3 * 80 * 1 h = 240.
        assertEquals(TrainingBurnUi(gross = 320, net = 240, strength = 320, cardio = 0), training)
    }

    @Test
    fun `the weight of the day comes from the weight log`() = runTest {
        // The entry of the 2nd is the newest on or before the 3rd; the one of the 4th is after it and not used.
        body.weightsFlow.value = listOf(WeightEntry(LocalDate.of(2026, 11, 4), 70.0), WeightEntry(LocalDate.of(2026, 11, 2), 90.0))
        history.days.value = mapOf(trainedDate to listOf(weightsOnly))
        start()
        viewModel.selectDay(trainedDate)
        runCurrent()

        // Gross 4 * 90 * 1 = 360. Net 3 * 90 * 1 = 270.
        assertEquals(TrainingBurnUi(gross = 360, net = 270, strength = 360, cardio = 0), training)
    }

    @Test
    fun `cardio is counted apart from the strength part`() = runTest {
        body.weightsFlow.value = listOf(WeightEntry(LocalDate.of(2026, 11, 2), 90.0))
        history.days.value = mapOf(trainedDate to listOf(withCardio))
        start()
        viewModel.selectDay(trainedDate)
        runCurrent()

        // Strength gross 4 * 90 * 1 = 360; cardio gross is the 150 logged: gross 510.
        // Net: strength 3 * 90 = 270, cardio 150 - (bmr at 90 kg, 1850 / 1440) * 60 = 72.9; total 342.9, shown 340.
        assertEquals(TrainingBurnUi(gross = 510, net = 340, strength = 360, cardio = 150), training)
    }

    @Test
    fun `a day with warm-ups only has no training burn`() = runTest {
        val warmUps = weightsOnly.copy(
            machines = listOf(SessionMachine(legPress, weightSets.map { it.copy(type = SetType.WARMUP) })),
        )
        history.days.value = mapOf(trainedDate to listOf(warmUps))
        start()
        viewModel.selectDay(trainedDate)
        runCurrent()

        assertNull(training)
    }

    @Test
    fun `a day without sessions has no training burn`() = runTest {
        start()
        viewModel.selectDay(trainedDate)
        runCurrent()

        assertNull(training)
    }

    @Test
    fun `without a profile there is no training burn`() = runTest {
        body.profileFlow.value = null
        history.days.value = mapOf(trainedDate to listOf(weightsOnly))
        start()
        viewModel.selectDay(trainedDate)
        runCurrent()

        assertNull(training)
    }

    @Test
    fun `with the estimate switched off there is no training burn`() = runTest {
        body.showFlow.value = false
        history.days.value = mapOf(trainedDate to listOf(weightsOnly))
        start()
        viewModel.selectDay(trainedDate)
        runCurrent()

        assertNull(training)
    }
}
