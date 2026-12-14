package com.boratreino.core.data

import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.Routine
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.model.SetDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** Today keeps showing a routine it finished today, with its working sets per machine, when no session is open. */
class TodayFinishedRoutineTest {
    // Monday, 2 November 2026, evening (UTC).
    private val monday: Instant = Instant.parse("2026-11-02T18:00:00Z")
    private lateinit var store: FakeWorkoutStore
    private lateinit var clock: TestClock
    private lateinit var routines: RoutineRepository
    private lateinit var training: TrainingRepository
    private lateinit var machines: MachineRepository

    @Before
    fun setUp() {
        store = FakeWorkoutStore()
        clock = TestClock(monday)
        routines = DefaultRoutineRepository(store)
        training = DefaultTrainingRepository(store, clock, routines)
        machines = DefaultMachineRepository(store)
    }

    private suspend fun machine(name: String): Long =
        machines.save(Machine(0, name, MuscleGroup.LEGS, MachineKind.WEIGHT_REPS, 5.0, null, null, false))

    /** Saves a routine with the given machines (3 x 8-12 each); returns its id. */
    private suspend fun routine(shortName: String, vararg machineIds: Long): Long = routines.saveRoutine(
        Routine(id = 0, planId = 0, name = "Routine $shortName", shortName = shortName, position = 0, weekdays = emptySet()),
        machineIds.mapIndexed { i, id -> RoutineItem(0, id, i, 3, 8, 12) },
    )

    private suspend fun plan() = training.observeTodayPlan().first()

    /** Logs [times] working sets on [machineId], one minute apart. */
    private suspend fun log(machineId: Long, times: Int) {
        repeat(times) {
            clock.advance(Duration.ofMinutes(1))
            training.logSet(machineId, SetDraft(100.0, 10))
        }
    }

    @Test
    fun `a routine finished today with no open session counts its working sets per machine`() = runTest {
        val press = machine("Leg press")
        val lat = machine("Lat pulldown")
        val a = routine("A", press, lat)
        log(press, 3)
        log(lat, 2)
        training.finishSession()

        val plan = plan()

        assertNull(training.observeOpenSession().first())
        assertEquals(a, plan.active?.routine?.id)
        assertEquals(mapOf(press to 3, lat to 2), plan.finishedToday)
    }

    @Test
    fun `warm-up sets are not counted as finished working sets`() = runTest {
        val press = machine("Leg press")
        val a = routine("A", press)
        training.logWarmups(press, listOf(SetDraft(20.0, 10), SetDraft(30.0, 8)))
        log(press, 3)
        training.finishSession()

        val plan = plan()

        assertEquals(a, plan.active?.routine?.id)
        assertEquals(mapOf(press to 3), plan.finishedToday)
    }

    @Test
    fun `an open session leaves the finished counts empty`() = runTest {
        val press = machine("Leg press")
        val a = routine("A", press)
        log(press, 3)
        training.finishSession()
        log(press, 1)

        val plan = plan()

        assertNotNull(training.observeOpenSession().first())
        assertEquals(a, plan.active?.routine?.id)
        assertEquals(emptyMap<Long, Int>(), plan.finishedToday)
    }

    @Test
    fun `a routine finished yesterday gives no finished counts today`() = runTest {
        val press = machine("Leg press")
        val a = routine("A", press)
        // Sunday, 1 November 2026, evening; then Monday comes.
        clock.now = Instant.parse("2026-11-01T18:00:00Z")
        log(press, 3)
        training.finishSession()
        clock.now = monday

        val plan = plan()

        assertNull(training.observeOpenSession().first())
        assertEquals(a, plan.active?.routine?.id)
        assertEquals(emptyMap<Long, Int>(), plan.finishedToday)
    }

    @Test
    fun `a session of another routine gives no finished counts for the active one`() = runTest {
        val press = machine("Leg press")
        val lat = machine("Lat pulldown")
        val a = routine("A", press)
        val b = routine("B", lat)
        training.chooseRoutine(RoutineChoice.Chosen(b))
        log(lat, 3)
        training.finishSession()

        val plan = plan()

        assertNull(training.observeOpenSession().first())
        assertEquals(a, plan.active?.routine?.id)
        assertEquals(emptyMap<Long, Int>(), plan.finishedToday)
    }
}
