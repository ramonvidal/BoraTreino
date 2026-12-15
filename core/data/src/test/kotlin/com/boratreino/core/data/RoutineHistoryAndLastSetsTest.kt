package com.boratreino.core.data

import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.Routine
import com.boratreino.core.model.Session
import com.boratreino.core.model.SetType
import com.boratreino.core.model.WorkoutSet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** HistoryRepository.observeRoutineHistory and observeLastSets, over the fake store. */
class RoutineHistoryAndLastSetsTest {
    private val zone: ZoneId = ZoneId.of("America/Sao_Paulo")
    private val now: Instant = Instant.parse("2026-11-11T18:00:00Z")
    private lateinit var store: FakeWorkoutStore
    private lateinit var history: HistoryRepository
    private lateinit var machines: MachineRepository

    @Before
    fun setUp() {
        store = FakeWorkoutStore()
        val clock = TestClock(now, zone)
        val training = DefaultTrainingRepository(store, clock, DefaultRoutineRepository(store))
        history = DefaultHistoryRepository(store, clock, training)
        machines = DefaultMachineRepository(store)
    }

    private fun at(date: String, time: String = "10:00"): Instant =
        LocalDate.parse(date).atTime(LocalTime.parse(time)).atZone(zone).toInstant()

    private suspend fun machine(name: String, group: MuscleGroup = MuscleGroup.BACK): Long =
        machines.save(Machine(0, name, group, MachineKind.WEIGHT_REPS, 2.5, null, null, false))

    private suspend fun routine(shortName: String): Long {
        val plan = store.ensurePlan()
        return store.insertRoutine(
            Routine(
                id = 0,
                planId = plan.id,
                name = "Routine $shortName",
                shortName = shortName,
                position = store.allRoutines().size + 1,
                weekdays = emptySet(),
            ),
        )
    }

    private suspend fun session(startedAt: Instant, endedAt: Instant? = startedAt, routineId: Long? = null): Long =
        store.insertSession(Session(id = 0, startedAt = startedAt, endedAt = endedAt, routineId = routineId, note = null))

    private suspend fun storeSet(
        sessionId: Long,
        machineId: Long,
        position: Int,
        loggedAt: Instant,
        weightKg: Double = 40.0,
        reps: Int = 10,
        type: SetType = SetType.NORMAL,
    ): WorkoutSet {
        val draft = WorkoutSet(
            id = 0, sessionId = sessionId, machineId = machineId, position = position,
            weightKg = weightKg, reps = reps, seconds = null, calories = null, distanceM = null,
            loggedAt = loggedAt, type = type,
        )
        return draft.copy(id = store.insertSet(draft))
    }

    // observeRoutineHistory

    @Test
    fun `only finished sessions of the routine are listed`() = runTest {
        val a = routine("A")
        val finished = session(at("2026-10-20"), endedAt = at("2026-10-20", "11:00"), routineId = a)
        session(at("2026-10-27"), endedAt = null, routineId = a)

        val ids = history.observeRoutineHistory(a).first().map { it.detail.session.id }

        assertEquals(listOf(finished), ids)
    }

    @Test
    fun `sessions of other routines are left out`() = runTest {
        val a = routine("A")
        val b = routine("B")
        val ofA = session(at("2026-10-20"), routineId = a)
        session(at("2026-10-21"), routineId = b)
        session(at("2026-10-22"), routineId = null)

        val ids = history.observeRoutineHistory(a).first().map { it.detail.session.id }

        assertEquals(listOf(ofA), ids)
    }

    @Test
    fun `sessions are listed newest first`() = runTest {
        val a = routine("A")
        val oct20 = session(at("2026-10-20"), routineId = a)
        val nov2 = session(at("2026-11-02"), routineId = a)
        val oct27 = session(at("2026-10-27"), routineId = a)

        val ids = history.observeRoutineHistory(a).first().map { it.detail.session.id }

        assertEquals(listOf(nov2, oct27, oct20), ids)
    }

    @Test
    fun `sessions that start at the same instant are listed by higher id first`() = runTest {
        val a = routine("A")
        val start = at("2026-10-20")
        val first = session(start, routineId = a)
        val second = session(start, routineId = a)

        val ids = history.observeRoutineHistory(a).first().map { it.detail.session.id }

        assertEquals(listOf(second, first), ids)
    }

    @Test
    fun `a heavier set than the machine's earlier sets is a record in its session`() = runTest {
        val a = routine("A")
        val m = machine("Puxada")
        val october = session(at("2026-10-20"), routineId = a)
        storeSet(october, m, position = 0, loggedAt = at("2026-10-20"), weightKg = 100.0, reps = 10)
        val november = session(at("2026-10-27"), routineId = a)
        val record = storeSet(november, m, position = 0, loggedAt = at("2026-10-27"), weightKg = 105.0, reps = 8)

        val entries = history.observeRoutineHistory(a).first()

        assertEquals(november, entries[0].detail.session.id)
        assertEquals(setOf(record.id), entries[0].recordSetIds)
        assertEquals(october, entries[1].detail.session.id)
        assertTrue(entries[1].recordSetIds.isEmpty())
    }

    @Test
    fun `earlier sets of another routine count against a record`() = runTest {
        val a = routine("A")
        val b = routine("B")
        val m = machine("Puxada")
        val ofB = session(at("2026-10-10"), routineId = b)
        storeSet(ofB, m, position = 0, loggedAt = at("2026-10-10"), weightKg = 100.0, reps = 10)
        val ofA = session(at("2026-10-20"), routineId = a)
        val record = storeSet(ofA, m, position = 0, loggedAt = at("2026-10-20"), weightKg = 105.0, reps = 10)

        val entry = history.observeRoutineHistory(a).first().single()

        assertEquals(setOf(record.id), entry.recordSetIds)
    }

    // observeLastSets

    @Test
    fun `the latest finished session of each machine supplies its last sets`() = runTest {
        val a = routine("A")
        val m = machine("Puxada")
        val earlier = session(at("2026-10-20"), endedAt = at("2026-10-20", "11:00"), routineId = a)
        storeSet(earlier, m, position = 0, loggedAt = at("2026-10-20"), weightKg = 40.0)
        storeSet(earlier, m, position = 1, loggedAt = at("2026-10-20", "10:05"), weightKg = 40.0)
        val latest = session(at("2026-10-27"), endedAt = at("2026-10-27", "11:00"), routineId = a)
        val kept = storeSet(latest, m, position = 0, loggedAt = at("2026-10-27"), weightKg = 45.0, reps = 8)

        val last = history.observeLastSets(setOf(m)).first()

        assertEquals(listOf(kept.id), last.getValue(m).map { it.id })
    }

    @Test
    fun `an open session is not used for the last sets`() = runTest {
        val m = machine("Puxada")
        val finished = session(at("2026-10-27"), endedAt = at("2026-10-27", "11:00"))
        val kept = storeSet(finished, m, position = 0, loggedAt = at("2026-10-27"), weightKg = 45.0)
        val open = session(at("2026-11-02"), endedAt = null)
        storeSet(open, m, position = 0, loggedAt = at("2026-11-02"), weightKg = 50.0)

        val last = history.observeLastSets(setOf(m)).first()

        assertEquals(listOf(kept.id), last.getValue(m).map { it.id })
    }

    @Test
    fun `warm-up sets are left out of the last sets`() = runTest {
        val m = machine("Puxada")
        val finished = session(at("2026-10-27"), endedAt = at("2026-10-27", "11:00"))
        val working = storeSet(finished, m, position = 0, loggedAt = at("2026-10-27"), weightKg = 45.0)
        storeSet(finished, m, position = 1, loggedAt = at("2026-10-27", "10:01"), weightKg = 20.0, reps = 15, type = SetType.WARMUP)

        val last = history.observeLastSets(setOf(m)).first()

        assertEquals(listOf(working.id), last.getValue(m).map { it.id })
    }

    @Test
    fun `the last sets come in position order`() = runTest {
        val m = machine("Puxada")
        val finished = session(at("2026-10-27"), endedAt = at("2026-10-27", "11:00"))
        val third = storeSet(finished, m, position = 2, loggedAt = at("2026-10-27", "10:02"))
        val first = storeSet(finished, m, position = 0, loggedAt = at("2026-10-27"))
        val second = storeSet(finished, m, position = 1, loggedAt = at("2026-10-27", "10:01"))

        val last = history.observeLastSets(setOf(m)).first()

        assertEquals(listOf(first.id, second.id, third.id), last.getValue(m).map { it.id })
    }

    @Test
    fun `a session of any routine supplies the last sets`() = runTest {
        val b = routine("B")
        val m = machine("Puxada")
        val ofB = session(at("2026-10-27"), endedAt = at("2026-10-27", "11:00"), routineId = b)
        val kept = storeSet(ofB, m, position = 0, loggedAt = at("2026-10-27"))

        val last = history.observeLastSets(setOf(m)).first()

        assertEquals(listOf(kept.id), last.getValue(m).map { it.id })
    }

    @Test
    fun `machines never done in a finished session are absent`() = runTest {
        val done = machine("Puxada")
        val onlyOpen = machine("Remada")
        val neverUsed = machine("Supino")
        val finished = session(at("2026-10-27"), endedAt = at("2026-10-27", "11:00"))
        storeSet(finished, done, position = 0, loggedAt = at("2026-10-27"))
        val open = session(at("2026-11-02"), endedAt = null)
        storeSet(open, onlyOpen, position = 0, loggedAt = at("2026-11-02"))

        val last = history.observeLastSets(setOf(done, onlyOpen, neverUsed)).first()

        assertEquals(setOf(done), last.keys)
        assertFalse(last.containsKey(onlyOpen))
        assertFalse(last.containsKey(neverUsed))
    }
}
