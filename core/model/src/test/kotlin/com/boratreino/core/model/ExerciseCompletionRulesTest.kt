package com.boratreino.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Whether logging the next set finishes the exercise of the active routine. */
class ExerciseCompletionRulesTest {
    private val t0: Instant = Instant.parse("2026-11-02T10:00:00Z")

    private val threeSets = RoutineItem(routineId = 1, machineId = 1, position = 0, targetSets = 3, repsMin = 8, repsMax = 12)

    private fun set(id: Long, type: SetType = SetType.NORMAL) =
        WorkoutSet(id, 1, 1, id.toInt(), 40.0, 10, null, null, null, t0.plusSeconds(id), type)

    private fun done(vararg types: SetType): List<WorkoutSet> =
        types.mapIndexed { i, type -> set(i + 1L, type) }

    @Test
    fun `no programmed sets means the exercise is never complete`() {
        assertFalse(ExerciseCompletionRules.completes(null, MachineKind.WEIGHT_REPS, done(SetType.NORMAL, SetType.NORMAL), true))
    }

    @Test
    fun `the first of three programmed sets does not complete the exercise`() {
        assertFalse(ExerciseCompletionRules.completes(threeSets, MachineKind.WEIGHT_REPS, emptyList(), true))
    }

    @Test
    fun `the second of three programmed sets does not complete the exercise`() {
        assertFalse(ExerciseCompletionRules.completes(threeSets, MachineKind.WEIGHT_REPS, done(SetType.NORMAL), true))
    }

    @Test
    fun `the third of three programmed sets completes the exercise`() {
        assertTrue(ExerciseCompletionRules.completes(threeSets, MachineKind.WEIGHT_REPS, done(SetType.NORMAL, SetType.NORMAL), true))
    }

    @Test
    fun `a set beyond the programmed ones still counts as completing`() {
        val four = done(SetType.NORMAL, SetType.NORMAL, SetType.NORMAL)

        assertTrue(ExerciseCompletionRules.completes(threeSets, MachineKind.WEIGHT_REPS, four, true))
    }

    @Test
    fun `a warm-up about to be logged never completes the exercise`() {
        val two = done(SetType.NORMAL, SetType.NORMAL)

        assertFalse(ExerciseCompletionRules.completes(threeSets, MachineKind.WEIGHT_REPS, two, false))
    }

    @Test
    fun `warm-ups already logged do not count towards the programmed sets`() {
        val oneWorkingTwoWarmUps = done(SetType.WARMUP, SetType.WARMUP, SetType.NORMAL)

        assertFalse(ExerciseCompletionRules.completes(threeSets, MachineKind.WEIGHT_REPS, oneWorkingTwoWarmUps, true))
    }

    @Test
    fun `drop and failure sets count as working sets`() {
        val dropAndFailure = done(SetType.DROP, SetType.FAILURE)

        assertTrue(ExerciseCompletionRules.completes(threeSets, MachineKind.WEIGHT_REPS, dropAndFailure, true))
    }

    @Test
    fun `cardio is complete after one set`() {
        val cardio = RoutineItem(routineId = 1, machineId = 2, position = 0, targetSets = 5, repsMin = 1, repsMax = 1)

        assertTrue(ExerciseCompletionRules.completes(cardio, MachineKind.CARDIO, emptyList(), true))
    }

    @Test
    fun `cardio with a warm-up is not complete`() {
        val cardio = RoutineItem(routineId = 1, machineId = 2, position = 0, targetSets = 5, repsMin = 1, repsMax = 1)

        assertFalse(ExerciseCompletionRules.completes(cardio, MachineKind.CARDIO, emptyList(), false))
    }

    @Test
    fun `a single programmed set is complete with its first working set`() {
        val single = threeSets.copy(targetSets = 1)

        assertTrue(ExerciseCompletionRules.completes(single, MachineKind.WEIGHT_REPS, emptyList(), true))
    }
}
