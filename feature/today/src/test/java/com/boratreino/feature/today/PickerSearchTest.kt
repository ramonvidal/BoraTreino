package com.boratreino.feature.today

import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.StarterMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The picker's search: case and accents are ignored, a blank query matches everything. Plain JVM. */
class PickerSearchTest {
    private fun machine(id: Long, name: String, group: MuscleGroup = MuscleGroup.LEGS, kind: MachineKind = MachineKind.WEIGHT_REPS) =
        Machine(id, name, group, kind, 2.5, null, null, false)

    private val spinning = machine(1, "Spinning", MuscleGroup.CARDIO, MachineKind.CARDIO)
    private val triceps = machine(2, "Tríceps pulley", MuscleGroup.ARMS)
    private val legPress = machine(3, "Leg press")
    private val all = listOf(spinning, triceps, legPress)

    // searchKey

    @Test
    fun `searchKey lowers case`() {
        assertEquals("spinning", searchKey("SPINNING"))
    }

    @Test
    fun `searchKey removes accents`() {
        assertEquals("triceps", searchKey("Tríceps"))
        assertEquals("eliptico", searchKey("Elíptico"))
        assertEquals("abdominal acao", searchKey("Abdominal Ação"))
    }

    @Test
    fun `searchKey trims the text`() {
        assertEquals("leg press", searchKey("  Leg press \n"))
    }

    @Test
    fun `searchKey of blank text is empty`() {
        assertEquals("", searchKey("   "))
    }

    // matchesSearch

    @Test
    fun `a blank query matches every name`() {
        assertTrue(matchesSearch("Spinning", ""))
        assertTrue(matchesSearch("Spinning", "   "))
    }

    @Test
    fun `spin finds Spinning`() {
        assertTrue(matchesSearch("Spinning", "spin"))
    }

    @Test
    fun `triceps finds Triceps with an accent`() {
        assertTrue(matchesSearch("Tríceps", "triceps"))
        assertTrue(matchesSearch("Tríceps", "TRÍCEPS"))
    }

    @Test
    fun `an accented query finds an unaccented name`() {
        assertTrue(matchesSearch("Triceps", "tríceps"))
    }

    @Test
    fun `the query may match the middle of a name`() {
        assertTrue(matchesSearch("Leg press", "press"))
        assertTrue(matchesSearch("Leg press", "g pr"))
    }

    @Test
    fun `a query that is not in the name does not match`() {
        assertFalse(matchesSearch("Leg press", "curl"))
    }

    @Test
    fun `a query longer than the name does not match`() {
        assertFalse(matchesSearch("Row", "rowing"))
    }

    @Test
    fun `spaces around the query are ignored`() {
        assertTrue(matchesSearch("Spinning", "  spin "))
    }

    // filterMachinesByName

    @Test
    fun `filterMachinesByName with a blank query keeps all`() {
        assertEquals(all, filterMachinesByName(all, ""))
        assertEquals(all, filterMachinesByName(all, "  "))
    }

    @Test
    fun `filterMachinesByName finds Spinning by spin`() {
        assertEquals(listOf(spinning), filterMachinesByName(all, "spin"))
    }

    @Test
    fun `filterMachinesByName finds Triceps pulley by triceps`() {
        assertEquals(listOf(triceps), filterMachinesByName(all, "triceps"))
    }

    @Test
    fun `filterMachinesByName keeps the order and finds several`() {
        assertEquals(listOf(triceps, legPress), filterMachinesByName(all, "e"))
    }

    @Test
    fun `filterMachinesByName with no match is empty`() {
        assertEquals(emptyList<Machine>(), filterMachinesByName(all, "zzz"))
    }

    // filterStartersByName

    private val treadmill = StarterMachine("Treadmill", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, "Esteira")
    private val elliptical = StarterMachine("Elliptical", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, "Elíptico")
    private val starters = listOf(treadmill, elliptical)

    @Test
    fun `filterStartersByName with a blank query keeps all`() {
        assertEquals(starters, filterStartersByName(starters, ""))
    }

    @Test
    fun `filterStartersByName matches the English name`() {
        assertEquals(listOf(treadmill), filterStartersByName(starters, "tread"))
    }

    @Test
    fun `filterStartersByName matches the Portuguese name`() {
        assertEquals(listOf(treadmill), filterStartersByName(starters, "esteira"))
    }

    @Test
    fun `filterStartersByName matches the Portuguese name without its accent`() {
        assertEquals(listOf(elliptical), filterStartersByName(starters, "eliptico"))
    }

    @Test
    fun `filterStartersByName with no match is empty`() {
        assertEquals(emptyList<StarterMachine>(), filterStartersByName(starters, "zzz"))
    }
}
