package com.boratreino.core.model

/** A muscle group's average working sets per week, with the exercises that make it up. */
data class GroupSets(val muscleGroup: MuscleGroup, val setsPerWeek: Double, val exercises: List<ExerciseSets>)

/** One machine's average working sets per week. */
data class ExerciseSets(val machineId: Long, val setsPerWeek: Double)

object MuscleSetRules {
    const val TARGET_LOW = 10
    const val TARGET_HIGH = 20

    /**
     * Average working sets per week per group over the last [blocks] 7-day blocks of report.weeks (blocks = 1: this
     * week; 4: last 4 weeks; fewer blocks available: those). Every non-CARDIO [MuscleGroup] appears (0.0 when
     * untrained), ordered by setsPerWeek desc then enum order; a group's exercises by setsPerWeek desc then machineId.
     */
    fun groups(report: StatsReport, blocks: Int): List<GroupSets> {
        val starts = report.weeks.map { it.weekStart }.takeLast(blocks.coerceAtLeast(0)).toSet()
        val divisor = starts.size.coerceAtLeast(1)
        val machineWeeks = report.muscleMachineWeeks.filter { it.weekStart in starts }
        return MuscleGroup.entries
            .filter { it != MuscleGroup.CARDIO }
            .map { group ->
                val exercises = machineWeeks.filter { it.muscleGroup == group }
                    .groupBy { it.machineId }
                    .map { (id, rows) -> ExerciseSets(id, rows.sumOf { it.workingSets }.toDouble() / divisor) }
                    .sortedWith(compareBy({ -it.setsPerWeek }, { it.machineId }))
                GroupSets(group, exercises.sumOf { it.setsPerWeek }, exercises)
            }
            .sortedWith(compareBy({ -it.setsPerWeek }, { it.muscleGroup }))
    }
}
