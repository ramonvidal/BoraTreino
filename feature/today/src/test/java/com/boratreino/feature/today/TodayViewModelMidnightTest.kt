package com.boratreino.feature.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.data.HistoryRepository
import com.boratreino.core.data.MachineRepository
import com.boratreino.core.data.RepeatOffer
import com.boratreino.core.data.RepeatOutcome
import com.boratreino.core.data.RoutineRepository
import com.boratreino.core.data.TrainingRepository
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.CardioDraft
import com.boratreino.core.model.DayKind
import com.boratreino.core.model.HealthExport
import com.boratreino.core.model.LoggedSet
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineLog
import com.boratreino.core.model.MachineUsage
import com.boratreino.core.model.OpenSession
import com.boratreino.core.model.RepeatMode
import com.boratreino.core.model.Routine
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.model.RoutinePlanWithRoutines
import com.boratreino.core.model.RoutineWithItems
import com.boratreino.core.model.ScheduleMode
import com.boratreino.core.model.Session
import com.boratreino.core.model.SessionDetail
import com.boratreino.core.model.SessionInfo
import com.boratreino.core.model.SessionMachine
import com.boratreino.core.model.SessionSummary
import com.boratreino.core.model.SetDraft
import com.boratreino.core.model.Sex
import com.boratreino.core.model.StarterMachine
import com.boratreino.core.model.TodayPlan
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.notify.RestTimer
import com.boratreino.core.notify.RestTimerState
import com.boratreino.core.testing.StubHistoryRepository
import com.boratreino.core.testing.StubMachineRepository
import com.boratreino.core.testing.StubRoutineRepository
import com.boratreino.core.testing.StubTrainingRepository
import com.boratreino.core.testing.TestClock
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import com.boratreino.core.data.RemovedSets

/** A history with one state flow per date; remembers every date it was asked for. */
private class PerDayHistory : StubHistoryRepository() {
    private val days = mutableMapOf<LocalDate, MutableStateFlow<List<SessionDetail>>>()
    val asked = mutableListOf<LocalDate>()

    fun day(date: LocalDate): MutableStateFlow<List<SessionDetail>> = days.getOrPut(date) { MutableStateFlow(emptyList()) }

    override fun observeDay(date: LocalDate): Flow<List<SessionDetail>> {
        asked += date
        return day(date)
    }

    override fun observeMonth(month: YearMonth): Flow<Map<LocalDate, List<SessionInfo>>> = emptyFlow()
    override fun observeSession(sessionId: Long): Flow<SessionDetail?> = emptyFlow()
    override fun observeTrainingDates(): Flow<Set<LocalDate>> = emptyFlow()
    override fun observeClosedSessionExports(sinceDays: Int): Flow<List<HealthExport>> = emptyFlow()
    override fun observeSessionIds(): Flow<Set<Long>> = emptyFlow()
}

/** The energy line follows the clock's date: it is recomputed for the new day after midnight. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TodayViewModelMidnightTest {
    private val sample = TodaySamples
    private val day1 = LocalDate.of(2026, 11, 5)
    private val day2 = LocalDate.of(2026, 11, 6)
    private val day3 = LocalDate.of(2026, 11, 7)
    private val profile = BodyProfile(Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0)

    // Wake-up: the 12 hours left of the day plus the 1 second margin.
    private val firstWakeMs = 12 * 3_600_000L + 1_000L

    // From 00:00:05 the day has 86395 s left, plus the 1 second margin.
    private val fullDayWakeMs = 86_395_000L + 1_000L

    private class MidTraining : StubTrainingRepository() {
        override fun observeTodayPlan(): Flow<TodayPlan> =
            MutableStateFlow(TodayPlan(ScheduleMode.IN_TURN, emptyList(), null, RoutineChoice.Suggested, null, restDay = false))
        override fun observeMachineLog(machineId: Long): Flow<MachineLog?> = emptyFlow()
    }

    private class MidMachines : StubMachineRepository() {
        override suspend fun delete(machineId: Long): Boolean = true
    }

    private class MidRoutines : StubRoutineRepository() {
        override fun observePlan(): Flow<RoutinePlanWithRoutines> = emptyFlow()
        override fun observeRoutine(id: Long): Flow<RoutineWithItems?> = emptyFlow()
    }

    private class MidRest : RestTimer {
        override val state: StateFlow<RestTimerState> = MutableStateFlow(RestTimerState())
        override val finished: SharedFlow<Unit> = MutableSharedFlow()
        override fun start(seconds: Int, machineId: Long?) = Unit
        override fun extend(seconds: Int) = Unit
        override fun skip() = Unit
    }

    private lateinit var history: PerDayHistory
    private lateinit var body: FakeBodySettings
    private lateinit var clock: TestClock
    private lateinit var viewModel: TodayViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        history = PerDayHistory()
        body = FakeBodySettings()
        body.profileFlow.value = profile
        clock = TestClock("2026-11-05T12:00:00Z")
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.start() {
        viewModel = TodayViewModel(MidTraining(), MidMachines(), MidRoutines(), MidRest(), history, body, com.boratreino.core.testing.StubMeasurementRepository(), clock)
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
    }

    private fun yesterdaySession() = Session(
        id = 1L,
        startedAt = Instant.parse("2026-11-05T10:00:00Z"),
        endedAt = Instant.parse("2026-11-05T10:30:00Z"),
        routineId = null,
        note = null,
    )

    private fun yesterdaySet() = WorkoutSet(
        id = 1L, sessionId = 1L, machineId = sample.legPress.id, position = 0,
        weightKg = 50.0, reps = 10, seconds = null, calories = null, distanceM = null,
        loggedAt = Instant.parse("2026-11-05T10:05:00Z"),
    )

    private fun TestScope.passMidnight(newClock: String, waitMs: Long) {
        clock.now = Instant.parse(newClock)
        advanceTimeBy(waitMs + 1)
        runCurrent()
    }

    private val energy get() = viewModel.state.value.energy

    @Test
    fun `at start the day asked for is the clock's date`() = runTest {
        start()

        assertEquals(listOf(day1), history.asked)
    }

    @Test
    fun `after midnight the history is asked for the new date`() = runTest {
        start()

        passMidnight("2026-11-06T00:00:05Z", firstWakeMs)

        assertEquals(listOf(day1, day2), history.asked)
    }

    @Test
    fun `a session logged yesterday no longer makes today trained`() = runTest {
        history.day(day1).value = listOf(SessionDetail(yesterdaySession(), null, listOf(SessionMachine(sample.legPress, listOf(yesterdaySet())))))
        start()
        // half an hour of training, net of the baseline: 2100 + (4 - 1) * 80 * 0.5 = 2220
        assertEquals(DayEnergyUi(2220, DayKind.TRAINED), energy?.copy(proteinGrams = null))

        passMidnight("2026-11-06T00:00:05Z", firstWakeMs)

        // the new day is empty and no routine is suggested: a rest day, 2100
        assertEquals(DayEnergyUi(2100, DayKind.REST), energy?.copy(proteinGrams = null))
    }

    @Test
    fun `the new day's sessions are used`() = runTest {
        start()
        assertEquals(DayEnergyUi(2100, DayKind.REST), energy?.copy(proteinGrams = null))

        passMidnight("2026-11-06T00:00:05Z", firstWakeMs)
        val session = Session(
            id = 2L,
            startedAt = Instant.parse("2026-11-06T00:00:00Z"),
            endedAt = Instant.parse("2026-11-06T00:03:00Z"),
            routineId = null,
            note = null,
        )
        val set = yesterdaySet().copy(id = 2L, sessionId = 2L, loggedAt = Instant.parse("2026-11-06T00:02:00Z"))
        history.day(day2).value = listOf(SessionDetail(session, null, listOf(SessionMachine(sample.legPress, listOf(set)))))
        runCurrent()

        assertEquals(DayKind.TRAINED, energy?.kind)
    }

    @Test
    fun `it keeps working across two midnights`() = runTest {
        start()

        passMidnight("2026-11-06T00:00:05Z", firstWakeMs)
        passMidnight("2026-11-07T00:00:05Z", fullDayWakeMs)

        assertEquals(listOf(day1, day2, day3), history.asked)
        assertEquals(DayEnergyUi(2100, DayKind.REST), energy?.copy(proteinGrams = null))
    }

    @Test
    fun `a clock that never moves does not spin`() = runTest {
        start()

        advanceUntilIdle()

        assertEquals(listOf(day1), history.asked)
        assertEquals(DayEnergyUi(2100, DayKind.REST), energy?.copy(proteinGrams = null))
    }
}
