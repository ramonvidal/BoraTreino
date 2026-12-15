package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RoutineSheetRulesTest {
    private val start: Instant = Instant.parse("2026-12-14T10:00:00Z")

    private fun item(machineId: Long, targetSets: Int) = RoutineItem(
        routineId = 1L,
        machineId = machineId,
        position = 0,
        targetSets = targetSets,
        repsMin = 8,
        repsMax = 12,
    )

    private fun set(
        id: Long,
        machineId: Long = 1L,
        kg: Double? = 100.0,
        reps: Int? = 10,
        type: SetType = SetType.NORMAL,
    ) = WorkoutSet(
        id = id,
        sessionId = 1L,
        machineId = machineId,
        position = id.toInt(),
        weightKg = kg,
        reps = reps,
        seconds = null,
        calories = null,
        distanceM = null,
        loggedAt = start,
        type = type,
    )

    private fun machine(id: Long) = Machine(
        id = id,
        name = "Machine $id",
        muscleGroup = MuscleGroup.LEGS,
        kind = MachineKind.WEIGHT_REPS,
        stepKg = 2.5,
        setupNote = null,
        restSeconds = null,
        archived = false,
    )

    private fun detail(startedAt: Instant, endedAt: Instant?, vararg machines: SessionMachine) = SessionDetail(
        session = Session(id = 1L, startedAt = startedAt, endedAt = endedAt, routineId = 1L, note = null),
        routine = null,
        machines = machines.toList(),
    )

    @Test
    fun `planned sets add up the target sets of each group`() {
        val sets = RoutineSheetRules.plannedSetsByGroup(
            listOf(
                Triple(item(1L, 3), MachineKind.WEIGHT_REPS, MuscleGroup.LEGS),
                Triple(item(2L, 2), MachineKind.WEIGHT_REPS, MuscleGroup.LEGS),
                Triple(item(3L, 4), MachineKind.WEIGHT_REPS, MuscleGroup.BACK),
            ),
        )

        assertEquals(listOf(MuscleGroup.LEGS to 5, MuscleGroup.BACK to 4), sets)
    }

    @Test
    fun `the group with most planned sets comes first`() {
        val sets = RoutineSheetRules.plannedSetsByGroup(
            listOf(
                Triple(item(1L, 4), MachineKind.WEIGHT_REPS, MuscleGroup.LEGS),
                Triple(item(2L, 6), MachineKind.WEIGHT_REPS, MuscleGroup.BACK),
            ),
        )

        assertEquals(listOf(MuscleGroup.BACK to 6, MuscleGroup.LEGS to 4), sets)
    }

    @Test
    fun `ties are ordered by the muscle group order`() {
        val sets = RoutineSheetRules.plannedSetsByGroup(
            listOf(
                Triple(item(1L, 3), MachineKind.WEIGHT_REPS, MuscleGroup.CHEST),
                Triple(item(2L, 3), MachineKind.WEIGHT_REPS, MuscleGroup.LEGS),
            ),
        )

        assertEquals(listOf(MuscleGroup.LEGS to 3, MuscleGroup.CHEST to 3), sets)
    }

    @Test
    fun `cardio is left out of the planned sets`() {
        val sets = RoutineSheetRules.plannedSetsByGroup(
            listOf(
                Triple(item(1L, 1), MachineKind.CARDIO, MuscleGroup.LEGS),
                Triple(item(2L, 1), MachineKind.WEIGHT_REPS, MuscleGroup.CARDIO),
                Triple(item(3L, 2), MachineKind.WEIGHT_REPS, MuscleGroup.ARMS),
            ),
        )

        assertEquals(listOf(MuscleGroup.ARMS to 2), sets)
    }

    @Test
    fun `no items means no planned sets`() {
        assertEquals(emptyList<Pair<MuscleGroup, Int>>(), RoutineSheetRules.plannedSetsByGroup(emptyList()))
    }

    @Test
    fun `minutes are the whole minutes between start and end`() {
        val routine = detail(start, start.plusSeconds(52 * 60L), SessionMachine(machine(1L), emptyList()))

        assertEquals(52, RoutineSheetRules.minutes(routine))
    }

    @Test
    fun `minutes round down to whole minutes`() {
        val routine = detail(start, start.plusSeconds(90), SessionMachine(machine(1L), emptyList()))

        assertEquals(1, RoutineSheetRules.minutes(routine))
    }

    @Test
    fun `minutes are null while the session is open`() {
        val routine = detail(start, null, SessionMachine(machine(1L), emptyList()))

        assertNull(RoutineSheetRules.minutes(routine))
    }

    @Test
    fun `minutes are null when the session lasted under a minute`() {
        assertNull(RoutineSheetRules.minutes(detail(start, start, SessionMachine(machine(1L), emptyList()))))
        assertNull(RoutineSheetRules.minutes(detail(start, start.plusSeconds(59), SessionMachine(machine(1L), emptyList()))))
    }

    @Test
    fun `working sets count every machine and leave out warm-ups`() {
        val routine = detail(
            start,
            start.plusSeconds(1800),
            SessionMachine(machine(1L), listOf(set(1L, 1L), set(2L, 1L, type = SetType.WARMUP))),
            SessionMachine(machine(2L), listOf(set(3L, 2L, type = SetType.DROP), set(4L, 2L, type = SetType.FAILURE))),
        )

        assertEquals(3, RoutineSheetRules.workingSetCount(routine))
    }

    @Test
    fun `a session with no sets has no working sets`() {
        assertEquals(0, RoutineSheetRules.workingSetCount(detail(start, start, SessionMachine(machine(1L), emptyList()))))
    }

    @Test
    fun `tonnes are weight times reps of the working sets`() {
        val routine = detail(
            start,
            start.plusSeconds(1800),
            SessionMachine(machine(1L), listOf(set(1L, kg = 100.0, reps = 10))),
            SessionMachine(machine(2L), listOf(set(2L, 2L, kg = 50.0, reps = 8))),
        )

        assertEquals(1.4, RoutineSheetRules.tonnes(routine)!!, 1e-9)
    }

    @Test
    fun `warm-up sets are not counted in tonnes`() {
        val routine = detail(
            start,
            start.plusSeconds(1800),
            SessionMachine(
                machine(1L),
                listOf(set(1L, kg = 40.0, reps = 10, type = SetType.WARMUP), set(2L, kg = 100.0, reps = 10)),
            ),
        )

        assertEquals(1.0, RoutineSheetRules.tonnes(routine)!!, 1e-9)
    }

    @Test
    fun `tonnes are null when no set carries a load`() {
        val routine = detail(
            start,
            start.plusSeconds(1800),
            SessionMachine(
                machine(1L),
                listOf(set(1L, kg = 0.0, reps = 12), set(2L, kg = 100.0, reps = null), set(3L, kg = null, reps = 8)),
            ),
        )

        assertNull(RoutineSheetRules.tonnes(routine))
    }

    @Test
    fun `tonnes are null for a session with no sets`() {
        assertNull(RoutineSheetRules.tonnes(detail(start, start, SessionMachine(machine(1L), emptyList()))))
    }

    @Test
    fun `the last date is the first date, the newest session`() {
        val newest = LocalDate.of(2026, 12, 14)
        val older = LocalDate.of(2026, 12, 10)

        assertEquals(newest, RoutineSheetRules.lastDate(listOf(newest, older)))
    }

    @Test
    fun `the last date is null when there is no session`() {
        assertNull(RoutineSheetRules.lastDate(emptyList()))
    }
}
