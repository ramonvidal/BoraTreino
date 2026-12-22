package com.boratreino.core.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TodayOrderRulesTest {
    private val today = LocalDate.of(2026, 12, 22)
    private val ids = listOf(1L, 2L, 3L, 4L)

    private fun order(vararg machineIds: Long, date: LocalDate = today) = TodayOrder(date, machineIds.toList())

    // apply

    @Test
    fun `no order leaves the rows as they are`() {
        assertEquals(ids, TodayOrderRules.apply(ids, null, today))
    }

    @Test
    fun `an order of another day is ignored`() {
        val yesterday = order(4L, 3L, 2L, 1L, date = today.minusDays(1))

        assertEquals(ids, TodayOrderRules.apply(ids, yesterday, today))
    }

    @Test
    fun `an order of tomorrow is ignored too`() {
        assertEquals(ids, TodayOrderRules.apply(ids, order(4L, 3L, 2L, 1L, date = today.plusDays(1)), today))
    }

    @Test
    fun `a full order of today arranges every row`() {
        assertEquals(listOf(3L, 1L, 4L, 2L), TodayOrderRules.apply(ids, order(3L, 1L, 4L, 2L), today))
    }

    @Test
    fun `a partial order puts its rows first and the others after in their own order`() {
        assertEquals(listOf(4L, 2L, 1L, 3L), TodayOrderRules.apply(ids, order(4L, 2L), today))
    }

    @Test
    fun `stored ids that no longer exist are dropped`() {
        assertEquals(listOf(3L, 1L, 2L, 4L), TodayOrderRules.apply(ids, order(99L, 3L, 98L), today))
    }

    @Test
    fun `an empty order changes nothing`() {
        assertEquals(ids, TodayOrderRules.apply(ids, order(), today))
    }

    @Test
    fun `no rows stay no rows`() {
        assertEquals(emptyList<Long>(), TodayOrderRules.apply(emptyList(), order(1L, 2L), today))
    }

    @Test
    fun `a repeated id in the order is used once`() {
        assertEquals(listOf(2L, 1L, 3L, 4L), TodayOrderRules.apply(ids, order(2L, 1L, 2L), today))
    }

    // moved

    @Test
    fun `moved takes the item to the new place`() {
        assertEquals(listOf(2L, 3L, 1L, 4L), TodayOrderRules.moved(ids, 0, 2))
        assertEquals(listOf(4L, 1L, 2L, 3L), TodayOrderRules.moved(ids, 3, 0))
    }

    @Test
    fun `moved by one step swaps neighbours`() {
        assertEquals(listOf(2L, 1L, 3L, 4L), TodayOrderRules.moved(ids, 0, 1))
        assertEquals(listOf(1L, 2L, 4L, 3L), TodayOrderRules.moved(ids, 3, 2))
    }

    @Test
    fun `moved clamps a target past the ends`() {
        assertEquals(listOf(2L, 3L, 4L, 1L), TodayOrderRules.moved(ids, 0, 10))
        assertEquals(listOf(4L, 1L, 2L, 3L), TodayOrderRules.moved(ids, 3, -5))
    }

    @Test
    fun `moved to the same place changes nothing`() {
        assertEquals(ids, TodayOrderRules.moved(ids, 2, 2))
    }

    @Test
    fun `moved from a place outside the list changes nothing`() {
        assertEquals(ids, TodayOrderRules.moved(ids, -1, 1))
        assertEquals(ids, TodayOrderRules.moved(ids, 4, 0))
        assertEquals(emptyList<Long>(), TodayOrderRules.moved(emptyList(), 0, 1))
    }
}
