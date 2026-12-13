package com.boratreino.core.data

import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.RepeatMode
import com.boratreino.core.model.Routine
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.model.Session
import com.boratreino.core.model.WorkoutSet
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant

/**
 * "The previous session of the same routine" as seen from the repeat and from the training summary,
 * over the in-memory store. Written from the public API only.
 */
class PreviousSessionOfRoutineTest {
    private val now: Instant = Instant.parse("2026-12-10T18:00:00Z")
    private lateinit var store: FakeWorkoutStore
    private lateinit var clock: TestClock
    private lateinit var training: TrainingRepository
    private lateinit var routines: RoutineRepository
    private lateinit var machines: MachineRepository
    private var press = 0L

    @Before
    fun setUp() {
        store = FakeWorkoutStore()
        clock = TestClock(now)
        routines = DefaultRoutineRepository(store)
        machines = DefaultMachineRepository(store)
        training = DefaultTrainingRepository(store, clock, routines)
    }

    private fun daysFromNow(days: Long): Instant = now.plus(Duration.ofDays(days))

    private suspend fun machine(name: String): Long =
        machines.save(Machine(0, name, MuscleGroup.BACK, MachineKind.WEIGHT_REPS, 2.5, null, null, false))

    private suspend fun routine(shortName: String): Long = routines.saveRoutine(
        Routine(id = 0, planId = 0, name = "Routine $shortName", shortName = shortName, position = 0, weekdays = emptySet()),
        listOf(RoutineItem(0, press, 0, 3, 8, 12)),
    )

    /** A one-set session on the press. */
    private suspend fun session(startedAt: Instant, endedAt: Instant?, routineId: Long, kg: Double, reps: Int): Long {
        val id = store.insertSession(Session(id = 0, startedAt = startedAt, endedAt = endedAt, routineId = routineId, note = null))
        store.insertSet(WorkoutSet(0, id, press, 0, kg, reps, null, null, null, startedAt))
        return id
    }

    // Repeat

    @Test
    fun `repeating copies the latest earlier session of the routine and not a more recent one of another routine`() = runTest {
        press = machine("Leg press")
        val routineA = routine("A")
        val routineB = routine("B")
        session(daysFromNow(-10), daysFromNow(-10).plusSeconds(3600), routineA, 40.0, 10)
        session(daysFromNow(-3), daysFromNow(-3).plusSeconds(3600), routineA, 50.0, 8)
        session(daysFromNow(-1), daysFromNow(-1).plusSeconds(3600), routineB, 90.0, 3)
        training.chooseRoutine(RoutineChoice.Chosen(routineA))

        val outcome = requireNotNull(training.repeatLastTraining(RepeatMode.SAME))

        val copied = store.allSets().single { it.sessionId == outcome.sessionId }
        assertEquals(50.0, copied.weightKg)
        assertEquals(8, copied.reps)
    }

    @Test
    fun `repeating ignores a session of the routine that started after now`() = runTest {
        press = machine("Leg press")
        val routineA = routine("A")
        session(daysFromNow(-3), daysFromNow(-3).plusSeconds(3600), routineA, 50.0, 8)
        session(daysFromNow(1), daysFromNow(1).plusSeconds(3600), routineA, 99.0, 1)
        training.chooseRoutine(RoutineChoice.Chosen(routineA))

        val outcome = requireNotNull(training.repeatLastTraining(RepeatMode.SAME))

        val copied = store.allSets().single { it.sessionId == outcome.sessionId }
        assertEquals(50.0, copied.weightKg)
        assertEquals(8, copied.reps)
    }

    // Training summary

    @Test
    fun `the summary compares with the latest finished earlier session and ignores an unfinished one`() = runTest {
        press = machine("Leg press")
        val routineA = routine("A")
        // Finished, earlier: volume 50 x 8 = 400.
        session(daysFromNow(-3), daysFromNow(-3).plusSeconds(3600), routineA, 50.0, 8)
        // Unfinished and more recent: must not be the comparison.
        session(daysFromNow(-1), null, routineA, 200.0, 10)
        val current = session(now, now.plusSeconds(3600), routineA, 60.0, 10)

        val previous = requireNotNull(requireNotNull(training.trainingSummary(current)).previous)

        assertEquals(400.0, previous.volumeKg, 0.001)
        assertEquals(1, previous.workingSets)
    }
}
