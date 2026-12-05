package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutineItemTargetForTest {
    private fun item(targetSets: Int) = RoutineItem(
        routineId = 1L,
        machineId = 2L,
        position = 0,
        targetSets = targetSets,
        repsMin = 8,
        repsMax = 12,
    )

    @Test
    fun `a cardio item needs one entry whatever its stored target sets are`() {
        assertEquals(1, item(targetSets = 3).targetFor(MachineKind.CARDIO))
        assertEquals(1, item(targetSets = 1).targetFor(MachineKind.CARDIO))
        assertEquals(1, item(targetSets = 5).targetFor(MachineKind.CARDIO))
    }

    @Test
    fun `every other kind needs the stored target sets`() {
        val kinds = MachineKind.values().filter { it != MachineKind.CARDIO }
        for (kind in kinds) {
            assertEquals(kind.name, 4, item(targetSets = 4).targetFor(kind))
        }
    }

    @Test
    fun `the stored target sets are not changed for a cardio item`() {
        val stored = item(targetSets = 3)

        stored.targetFor(MachineKind.CARDIO)

        assertEquals(3, stored.targetSets)
    }
}
