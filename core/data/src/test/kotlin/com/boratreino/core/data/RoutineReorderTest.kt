package com.boratreino.core.data

import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.Routine
import com.boratreino.core.model.RoutineItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** `RoutineRepository.reorder`: the routine's own order, written when the owner taps "Save to routine". */
class RoutineReorderTest {
    private lateinit var store: FakeWorkoutStore
    private lateinit var routines: RoutineRepository
    private lateinit var machines: MachineRepository

    @Before
    fun setUp() {
        store = FakeWorkoutStore()
        routines = DefaultRoutineRepository(store)
        machines = DefaultMachineRepository(store)
    }

    private suspend fun machine(name: String): Long =
        machines.save(Machine(0, name, MuscleGroup.LEGS, MachineKind.WEIGHT_REPS, 2.5, null, null, false))

    private suspend fun save(shortName: String, items: List<RoutineItem>): Long = routines.saveRoutine(
        Routine(id = 0, planId = 0, name = "Treino $shortName", shortName = shortName, position = 0, weekdays = emptySet()),
        items,
    )

    private fun item(machineId: Long, sets: Int = 3, min: Int = 8, max: Int = 12) =
        RoutineItem(routineId = 0, machineId = machineId, position = 0, targetSets = sets, repsMin = min, repsMax = max)

    private suspend fun itemsOf(routineId: Long): List<RoutineItem> =
        requireNotNull(routines.observeRoutine(routineId).first()).items

    @Test
    fun `reorder arranges the machines and persists positions`() = runTest {
        val a = machine("Leg press")
        val b = machine("Leg curl")
        val c = machine("Pull-ups")
        val id = save("A", listOf(item(a), item(b), item(c)))

        routines.reorder(id, listOf(c, a, b))

        assertEquals(listOf(c, a, b), itemsOf(id).map { it.machineId })
        assertEquals(listOf(0, 1, 2), itemsOf(id).map { it.position })
    }

    @Test
    fun `reorder keeps each machine's target`() = runTest {
        val a = machine("Leg press")
        val b = machine("Leg curl")
        val id = save("A", listOf(item(a, 4, 6, 10), item(b, 2, 12, 15)))

        routines.reorder(id, listOf(b, a))

        val result = itemsOf(id)
        assertEquals(listOf(b, a), result.map { it.machineId })
        assertEquals(listOf(2, 4), result.map { it.targetSets })
        assertEquals(listOf(12, 6), result.map { it.repsMin })
        assertEquals(listOf(15, 10), result.map { it.repsMax })
    }

    @Test
    fun `reorder ignores machines that are not in the routine`() = runTest {
        val a = machine("Leg press")
        val b = machine("Leg curl")
        val extra = machine("Spinning")
        val id = save("A", listOf(item(a), item(b)))

        routines.reorder(id, listOf(extra, b, a))

        assertEquals(listOf(b, a), itemsOf(id).map { it.machineId })
    }

    @Test
    fun `reorder leaves machines it does not name in their slots`() = runTest {
        val a = machine("Leg press")
        val b = machine("Leg curl")
        val c = machine("Pull-ups")
        val id = save("A", listOf(item(a), item(b), item(c)))

        routines.reorder(id, listOf(c, a))

        assertEquals(listOf(c, b, a), itemsOf(id).map { it.machineId })
    }

    @Test
    fun `reorder leaves other routines alone`() = runTest {
        val a = machine("Leg press")
        val b = machine("Leg curl")
        val first = save("A", listOf(item(a), item(b)))
        val other = save("B", listOf(item(a), item(b)))

        routines.reorder(first, listOf(b, a))

        assertEquals(listOf(a, b), itemsOf(other).map { it.machineId })
    }

    @Test
    fun `reorder of a routine that is gone does nothing`() = runTest {
        val a = machine("Leg press")
        val id = save("A", listOf(item(a)))

        routines.reorder(id + 100L, listOf(a))

        assertEquals(listOf(a), itemsOf(id).map { it.machineId })
    }
}
