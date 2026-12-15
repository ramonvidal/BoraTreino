package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * MuscleSetRules.groups. "Today" is Wednesday 2026-11-11, so the four-week period has blocks starting 15 Oct,
 * 22 Oct, 29 Oct and 5 Nov (the last one ends today). A block of one week is this week alone.
 */
class MuscleSetRulesTest {
    private val today = LocalDate.of(2026, 11, 11)
    private val thisWeek = LocalDate.of(2026, 11, 6)
    private val firstBlock = LocalDate.of(2026, 10, 20)

    /** Machines and sets; each [sets] call logs one session on [date]. */
    private class Data {
        val machines = mutableListOf<Machine>()
        val sessions = mutableListOf<Session>()
        val sets = mutableListOf<WorkoutSet>()

        fun machine(id: Long, group: MuscleGroup, kind: MachineKind = MachineKind.WEIGHT_REPS) {
            machines += Machine(id, "Machine $id", group, kind, 2.5, null, null, false)
        }

        fun sets(machineId: Long, date: LocalDate, count: Int) {
            val sessionId = sessions.size + 1L
            val start = date.atTime(10, 0).toInstant(ZoneOffset.UTC)
            sessions += Session(sessionId, start, null, null, null)
            repeat(count) { i ->
                sets += WorkoutSet(
                    id = sets.size + 1L,
                    sessionId = sessionId,
                    machineId = machineId,
                    position = i,
                    weightKg = 40.0,
                    reps = 10,
                    seconds = null,
                    calories = null,
                    distanceM = null,
                    loggedAt = start.plusSeconds(60L * i),
                )
            }
        }

        fun cardioSets(machineId: Long, date: LocalDate, count: Int) {
            val sessionId = sessions.size + 1L
            val start = date.atTime(10, 0).toInstant(ZoneOffset.UTC)
            sessions += Session(sessionId, start, null, null, null)
            repeat(count) { i ->
                sets += WorkoutSet(
                    id = sets.size + 1L,
                    sessionId = sessionId,
                    machineId = machineId,
                    position = i,
                    weightKg = null,
                    reps = null,
                    seconds = 600,
                    calories = null,
                    distanceM = null,
                    loggedAt = start.plusSeconds(60L * i),
                )
            }
        }
    }

    private fun report(data: Data, period: StatsPeriod = StatsPeriod.FOUR_WEEKS): StatsReport =
        StatsRules.report(period, today, DayOfWeek.MONDAY, 3, data.machines, data.sessions, data.sets, ZoneOffset.UTC)

    private fun List<GroupSets>.of(group: MuscleGroup): GroupSets = first { it.muscleGroup == group }

    private val nonCardioOrder = listOf(
        MuscleGroup.LEGS,
        MuscleGroup.CHEST,
        MuscleGroup.BACK,
        MuscleGroup.SHOULDERS,
        MuscleGroup.ARMS,
        MuscleGroup.CORE,
    )

    @Test
    fun `one block counts only the sets of this week`() {
        val data = Data()
        data.machine(1, MuscleGroup.CHEST)
        data.sets(1, firstBlock, 5)
        data.sets(1, thisWeek, 3)

        val chest = MuscleSetRules.groups(report(data), blocks = 1).of(MuscleGroup.CHEST)

        assertEquals(3.0, chest.setsPerWeek, DELTA)
    }

    @Test
    fun `four blocks average the sets over the four weeks`() {
        val data = Data()
        data.machine(1, MuscleGroup.CHEST)
        data.sets(1, firstBlock, 5)
        data.sets(1, thisWeek, 3)

        val chest = MuscleSetRules.groups(report(data), blocks = 4).of(MuscleGroup.CHEST)

        assertEquals(2.0, chest.setsPerWeek, DELTA)
    }

    @Test
    fun `an empty week counts as zero in the average`() {
        val data = Data()
        data.machine(1, MuscleGroup.CHEST)
        data.sets(1, thisWeek, 4)

        val chest = MuscleSetRules.groups(report(data), blocks = 4).of(MuscleGroup.CHEST)

        assertEquals(1.0, chest.setsPerWeek, DELTA)
    }

    @Test
    fun `a fraction of a set per week is kept`() {
        val data = Data()
        data.machine(1, MuscleGroup.CHEST)
        data.sets(1, thisWeek, 2)

        val chest = MuscleSetRules.groups(report(data), blocks = 4).of(MuscleGroup.CHEST)

        assertEquals(0.5, chest.setsPerWeek, DELTA)
    }

    @Test
    fun `asking for more blocks than the period has uses the blocks there are`() {
        val data = Data()
        data.machine(1, MuscleGroup.CHEST)
        data.sets(1, thisWeek, 3)

        val chest = MuscleSetRules.groups(report(data, StatsPeriod.ONE_WEEK), blocks = 4).of(MuscleGroup.CHEST)

        assertEquals(3.0, chest.setsPerWeek, DELTA)
    }

    @Test
    fun `every non cardio group is listed with zero when untrained`() {
        val groups = MuscleSetRules.groups(report(Data()), blocks = 1)

        assertEquals(nonCardioOrder, groups.map { it.muscleGroup })
        groups.forEach { group ->
            assertEquals(0.0, group.setsPerWeek, DELTA)
            assertTrue(group.exercises.isEmpty())
        }
    }

    @Test
    fun `cardio machines never make a group`() {
        val data = Data()
        data.machine(1, MuscleGroup.CARDIO, MachineKind.CARDIO)
        data.cardioSets(1, thisWeek, 2)

        val groups = MuscleSetRules.groups(report(data), blocks = 1)

        assertEquals(nonCardioOrder, groups.map { it.muscleGroup })
        assertTrue(groups.all { group -> group.exercises.none { it.machineId == 1L } })
    }

    @Test
    fun `groups are ordered by sets per week, highest first`() {
        val data = Data()
        data.machine(1, MuscleGroup.LEGS)
        data.machine(2, MuscleGroup.BACK)
        data.machine(3, MuscleGroup.ARMS)
        data.sets(1, thisWeek, 2)
        data.sets(2, thisWeek, 6)
        data.sets(3, thisWeek, 4)

        val order = MuscleSetRules.groups(report(data), blocks = 1).map { it.muscleGroup }

        assertEquals(
            listOf(MuscleGroup.BACK, MuscleGroup.ARMS, MuscleGroup.LEGS, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.CORE),
            order,
        )
    }

    @Test
    fun `groups with equal sets are ordered by enum order`() {
        val data = Data()
        data.machine(1, MuscleGroup.BACK)
        data.machine(2, MuscleGroup.CHEST)
        data.sets(1, thisWeek, 2)
        data.sets(2, thisWeek, 2)

        val order = MuscleSetRules.groups(report(data), blocks = 1).map { it.muscleGroup }

        assertEquals(
            listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.LEGS, MuscleGroup.SHOULDERS, MuscleGroup.ARMS, MuscleGroup.CORE),
            order,
        )
    }

    @Test
    fun `a group's sets per week are the sum of its exercises`() {
        val data = Data()
        data.machine(1, MuscleGroup.CHEST)
        data.machine(2, MuscleGroup.CHEST)
        data.sets(1, thisWeek, 4)
        data.sets(2, thisWeek, 2)

        val chest = MuscleSetRules.groups(report(data), blocks = 1).of(MuscleGroup.CHEST)

        assertEquals(6.0, chest.setsPerWeek, DELTA)
        assertEquals(6.0, chest.exercises.sumOf { it.setsPerWeek }, DELTA)
    }

    @Test
    fun `exercises are ordered by sets per week then machine id`() {
        val data = Data()
        data.machine(1, MuscleGroup.CHEST)
        data.machine(2, MuscleGroup.CHEST)
        data.machine(3, MuscleGroup.CHEST)
        data.sets(2, thisWeek, 4)
        data.sets(1, thisWeek, 4)
        data.sets(3, thisWeek, 6)

        val exercises = MuscleSetRules.groups(report(data), blocks = 1).of(MuscleGroup.CHEST).exercises

        assertEquals(listOf(3L, 1L, 2L), exercises.map { it.machineId })
    }

    @Test
    fun `exercise sets are averaged over the same blocks as the group`() {
        val data = Data()
        data.machine(3, MuscleGroup.CHEST)
        data.sets(3, firstBlock, 4)
        data.sets(3, thisWeek, 6)

        val exercise = MuscleSetRules.groups(report(data), blocks = 4).of(MuscleGroup.CHEST).exercises.single()

        assertEquals(3L, exercise.machineId)
        assertEquals(2.5, exercise.setsPerWeek, DELTA)
    }

    private companion object {
        const val DELTA = 1e-9
    }
}
