package com.boratreino.feature.routines

import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.Routine
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.model.WorkoutSet
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/** Fixed routine-sheet data for the sheet tests and screenshots: two exercises, two finished sessions. */
internal object RoutineSheetSamples {
    private val loggedAt: Instant = Instant.parse("2026-12-14T13:00:00Z")

    private fun set(id: Long, machineId: Long, position: Int, kg: Double, reps: Int) = WorkoutSet(
        id = id,
        sessionId = 1L,
        machineId = machineId,
        position = position,
        weightKg = kg,
        reps = reps,
        seconds = null,
        calories = null,
        distanceM = null,
        loggedAt = loggedAt,
    )

    val routine = Routine(
        id = 1L,
        planId = 1L,
        name = "Treino A",
        shortName = "A",
        position = 0,
        weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
    )

    /** Leg press: 3 x 8-12 (last time 125 x 10, 125 x 8); lat pulldown: 4 x 10 (never done). */
    val exercises = listOf(
        SheetExercise(
            machine = GymSamples.legPress,
            item = RoutineItem(routineId = 1L, machineId = 1L, position = 0, targetSets = 3, repsMin = 8, repsMax = 12),
            lastSets = listOf(set(91L, 1L, 0, 125.0, 10), set(92L, 1L, 1, 125.0, 8)),
        ),
        SheetExercise(
            machine = GymSamples.latPulldown,
            item = RoutineItem(routineId = 1L, machineId = 3L, position = 1, targetSets = 4, repsMin = 10, repsMax = 10),
        ),
    )

    /** Planned sets per group: back 4 (lat pulldown), legs 3 (leg press). */
    val groupSets: List<Pair<MuscleGroup, Int>> = listOf(MuscleGroup.BACK to 4, MuscleGroup.LEGS to 3)

    /** Newest first: 14 Dec has a record (the 125 x 10 of leg press); 10 Dec has no load for its tonnes. */
    val history = listOf(
        SheetHistoryBlock(
            sessionId = 11L,
            date = LocalDate.of(2026, 12, 14),
            minutes = 52,
            setCount = 3,
            tonnes = 3.0,
            machines = listOf(
                SheetHistoryMachine(
                    machine = GymSamples.legPress,
                    sets = listOf(set(201L, 1L, 0, 125.0, 10), set(202L, 1L, 1, 125.0, 8)),
                    recordSetIds = setOf(201L),
                ),
                SheetHistoryMachine(
                    machine = GymSamples.latPulldown,
                    sets = listOf(set(203L, 3L, 0, 60.0, 12)),
                ),
            ),
        ),
        SheetHistoryBlock(
            sessionId = 10L,
            date = LocalDate.of(2026, 12, 10),
            minutes = 45,
            setCount = 2,
            tonnes = 0.9,
            machines = listOf(
                SheetHistoryMachine(
                    machine = GymSamples.legPress,
                    sets = listOf(set(301L, 1L, 0, 80.0, 6), set(302L, 1L, 1, 80.0, 5)),
                ),
            ),
        ),
    )

    /** The sheet with exercises and two sessions. */
    val sheet = RoutineSheetUiState(
        loading = false,
        routine = routine,
        exercises = exercises,
        groupSets = groupSets,
        history = history,
        lastDate = LocalDate.of(2026, 12, 14),
    )

    /** A routine nobody has trained yet. */
    val neverDone = sheet.copy(history = emptyList(), lastDate = null)
}
