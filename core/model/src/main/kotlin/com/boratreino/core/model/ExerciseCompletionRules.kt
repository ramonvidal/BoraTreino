package com.boratreino.core.model

/** When logging a set finishes an exercise of the routine. Shared by the machine screen and the rest notification. */
object ExerciseCompletionRules {
    /**
     * True when the set about to be logged is the one that completes the programmed sets of this exercise:
     * [target] is the exercise's item in the active routine (null = no programmed sets, never complete),
     * [workingSet] is false for a warm-up, [thisSession] holds the sets logged before this one.
     */
    fun completes(target: RoutineItem?, kind: MachineKind, thisSession: List<WorkoutSet>, workingSet: Boolean): Boolean {
        val programmed = target?.targetFor(kind) ?: return false
        return workingSet && thisSession.working().size + 1 >= programmed
    }
}
