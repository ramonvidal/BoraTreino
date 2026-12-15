package com.boratreino.core.model

import java.time.Duration
import java.time.LocalDate

/** Small figures the routine sheet shows (Ficha and Histórico tabs); plain Kotlin so they stay easy to check. */
object RoutineSheetRules {
    private const val KG_PER_TONNE = 1000.0

    /**
     * Planned sets per non-cardio muscle group of a sheet, most sets first (ties in enum order).
     * [items] are paired with their machine's kind and group.
     */
    fun plannedSetsByGroup(items: List<Triple<RoutineItem, MachineKind, MuscleGroup>>): List<Pair<MuscleGroup, Int>> =
        items.filter { (_, kind, group) -> kind != MachineKind.CARDIO && group != MuscleGroup.CARDIO }
            .groupBy({ it.third }, { it.first.targetSets })
            .map { (group, sets) -> group to sets.sum() }
            .sortedWith(compareByDescending<Pair<MuscleGroup, Int>> { it.second }.thenBy { it.first.ordinal })

    /** Whole minutes between the session's start and end; null while open or when it lasted under a minute. */
    fun minutes(detail: SessionDetail): Int? {
        val end = detail.session.endedAt ?: return null
        val minutes = Duration.between(detail.session.startedAt, end).toMinutes().toInt()
        return minutes.takeIf { it > 0 }
    }

    /** Working sets of the session, all machines. */
    fun workingSetCount(detail: SessionDetail): Int = detail.machines.sumOf { it.sets.working().size }

    /** Weight x reps of the working sets in tonnes; null when nothing carries a load. */
    fun tonnes(detail: SessionDetail): Double? {
        val kg = detail.machines.flatMap { it.sets.working() }.sumOf { set ->
            val reps = set.reps ?: 0
            val weight = set.weightKg ?: 0.0
            if (reps > 0 && weight > 0.0) weight * reps else 0.0
        }
        return (kg / KG_PER_TONNE).takeIf { it > 0.0 }
    }

    /** The newest session's date (the list is newest first), or null. */
    fun lastDate(dates: List<LocalDate>): LocalDate? = dates.firstOrNull()
}
