package com.boratreino.feature.today

import org.junit.Assert.assertEquals
import org.junit.Test

/** The drag arithmetic of Today's reorder, and the whole order stored after a drop. Plain JVM. */
class TodayReorderStepTest {
    private val order = listOf(1L, 2L, 3L)
    private val heights = mapOf(1L to 100, 2L to 100, 3L to 100)

    // reorderStep

    @Test
    fun `no movement changes nothing`() {
        val step = reorderStep(order, 2L, 0f, heights)

        assertEquals(order, step.order)
        assertEquals(0f, step.offset, 0f)
    }

    @Test
    fun `a small drag stays in its slot`() {
        val step = reorderStep(order, 2L, 40f, heights)

        assertEquals(order, step.order)
        assertEquals(40f, step.offset, 0f)
    }

    @Test
    fun `dragging past the middle of the row below swaps them`() {
        val step = reorderStep(order, 1L, 120f, heights)

        assertEquals(listOf(2L, 1L, 3L), step.order)
        // The offset is taken from the new slot: 120 - 100.
        assertEquals(20f, step.offset, 0.001f)
    }

    @Test
    fun `dragging past the middle of the row above swaps them`() {
        val step = reorderStep(order, 3L, -120f, heights)

        assertEquals(listOf(1L, 3L, 2L), step.order)
        assertEquals(-20f, step.offset, 0.001f)
    }

    @Test
    fun `a long drag passes several rows`() {
        val step = reorderStep(order, 1L, 250f, heights)

        assertEquals(listOf(2L, 3L, 1L), step.order)
        assertEquals(50f, step.offset, 0.001f)
    }

    @Test
    fun `a drag beyond the last row stops at the end`() {
        val step = reorderStep(order, 1L, 900f, heights)

        assertEquals(listOf(2L, 3L, 1L), step.order)
    }

    @Test
    fun `the first row cannot go above the top`() {
        val step = reorderStep(order, 1L, -500f, heights)

        assertEquals(order, step.order)
    }

    @Test
    fun `rows of different heights swap at the middle between them`() {
        val tall = mapOf(1L to 100, 2L to 300, 3L to 100)

        // The middle of row 1 and row 2 is (100 + 300) / 2 = 200 px away.
        assertEquals(order, reorderStep(order, 1L, 190f, tall).order)
        assertEquals(listOf(2L, 1L, 3L), reorderStep(order, 1L, 210f, tall).order)
    }

    @Test
    fun `an id that is not in the order changes nothing`() {
        assertEquals(order, reorderStep(order, 9L, 500f, heights).order)
    }

    @Test
    fun `an unmeasured row changes nothing`() {
        assertEquals(order, reorderStep(order, 1L, 500f, emptyMap()).order)
    }

    // wholeOrder

    private fun rowsOf(vararg ids: Long) = ids.map { id ->
        RoutineMachineUi(TodaySamples.legPress.copy(id = id), TodaySamples.routineBItems[0], 0, done = false, highlighted = false)
    }

    private fun extrasOf(vararg ids: Long) = ids.map { id -> SessionMachineUi(TodaySamples.seatedRow.copy(id = id), null) }

    private val shown = RoutineUi(
        chips = emptyList(),
        freeSelected = false,
        activeName = "Routine B",
        activeId = 2L,
        machines = rowsOf(1L, 2L, 3L),
        alsoThisSession = extrasOf(8L, 9L),
    )

    @Test
    fun `reordering the routine rows keeps the extras after them`() {
        assertEquals(listOf(3L, 1L, 2L, 8L, 9L), wholeOrder(shown, listOf(3L, 1L, 2L)))
    }

    @Test
    fun `reordering the extras keeps the routine rows first`() {
        assertEquals(listOf(1L, 2L, 3L, 9L, 8L), wholeOrder(shown, listOf(9L, 8L)))
    }

    @Test
    fun `reordering the extras of a Free training has no routine rows`() {
        val free = shown.copy(machines = emptyList(), activeId = null)

        assertEquals(listOf(9L, 8L), wholeOrder(free, listOf(9L, 8L)))
    }
}
