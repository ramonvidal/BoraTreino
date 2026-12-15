package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * StatsReport.muscleMachineWeeks: the working sets of muscleWeeks split by machine. "Today" is Wednesday 2026-11-11;
 * the four-week period's blocks start 15 Oct, 22 Oct, 29 Oct and 5 Nov.
 */
class MuscleMachineWeeksTest {
    private val today = LocalDate.of(2026, 11, 11)
    private val block1 = LocalDate.of(2026, 10, 15)
    private val block4 = LocalDate.of(2026, 11, 5)

    private val machines = listOf(
        Machine(1, "Supino", MuscleGroup.CHEST, MachineKind.WEIGHT_REPS, 2.5, null, null, false),
        Machine(2, "Crucifixo", MuscleGroup.CHEST, MachineKind.WEIGHT_REPS, 2.5, null, null, false),
        Machine(3, "Puxada", MuscleGroup.BACK, MachineKind.WEIGHT_REPS, 2.5, null, null, false),
        Machine(4, "Leg press", MuscleGroup.LEGS, MachineKind.WEIGHT_REPS, 2.5, null, null, false),
    )

    private val sessions = mutableListOf<Session>()
    private val sets = mutableListOf<WorkoutSet>()

    /** Logs [count] working sets on [machineId] in one new session on [date]. */
    private fun log(machineId: Long, date: LocalDate, count: Int) {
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

    private fun report(): StatsReport {
        log(1, LocalDate.of(2026, 10, 15), 3)
        log(2, LocalDate.of(2026, 10, 16), 2)
        log(2, LocalDate.of(2026, 11, 6), 4)
        log(3, LocalDate.of(2026, 10, 15), 5)
        log(4, LocalDate.of(2026, 11, 7), 1)
        return StatsRules.report(StatsPeriod.FOUR_WEEKS, today, DayOfWeek.MONDAY, 3, machines, sessions, sets, ZoneOffset.UTC)
    }

    @Test
    fun `the machines of each week and group sum to the muscle week`() {
        val r = report()

        assertFalse(r.muscleWeeks.isEmpty())
        r.muscleWeeks.forEach { week ->
            val total = r.muscleMachineWeeks
                .filter { it.weekStart == week.weekStart && it.muscleGroup == week.muscleGroup }
                .sumOf { it.workingSets }
            assertEquals("${week.muscleGroup} week ${week.weekStart}", week.workingSets, total)
        }
    }

    @Test
    fun `no machine week exists without a matching muscle week`() {
        val r = report()

        val muscleKeys = r.muscleWeeks.map { it.weekStart to it.muscleGroup }.toSet()
        val machineKeys = r.muscleMachineWeeks.map { it.weekStart to it.muscleGroup }.toSet()
        assertEquals(muscleKeys, machineKeys)
    }

    @Test
    fun `sets of two machines in one group and week are split into two rows`() {
        val rows = report().muscleMachineWeeks

        assertEquals(
            setOf(
                MuscleMachineWeek(block1, MuscleGroup.CHEST, 2, 2),
                MuscleMachineWeek(block1, MuscleGroup.CHEST, 1, 3),
            ),
            rows.filter { it.weekStart == block1 && it.muscleGroup == MuscleGroup.CHEST }.toSet(),
        )
    }

    @Test
    fun `each row names the machine that did the sets`() {
        val rows = report().muscleMachineWeeks

        assertEquals(
            listOf(MuscleMachineWeek(block4, MuscleGroup.CHEST, 2, 4)),
            rows.filter { it.weekStart == block4 && it.muscleGroup == MuscleGroup.CHEST },
        )
        assertEquals(
            listOf(MuscleMachineWeek(block4, MuscleGroup.LEGS, 4, 1)),
            rows.filter { it.weekStart == block4 && it.muscleGroup == MuscleGroup.LEGS },
        )
    }
}
