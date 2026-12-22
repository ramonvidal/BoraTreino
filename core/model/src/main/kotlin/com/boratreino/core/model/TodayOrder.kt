package com.boratreino.core.model

import java.time.LocalDate

/** The order the owner gave today's exercises by dragging them; it only counts on [date]. */
data class TodayOrder(val date: LocalDate, val machineIds: List<Long>)

object TodayOrderRules {
    /**
     * [ids] (today's rows, in their natural order) arranged by [order]. An order of another day than [today] (or
     * null) changes nothing. Ids the order does not mention keep their places relative to each other and go after
     * the ordered ones; ids of the order that are not in [ids] are dropped.
     */
    fun apply(ids: List<Long>, order: TodayOrder?, today: LocalDate): List<Long> {
        if (order == null || order.date != today) return ids
        val present = ids.toSet()
        val ordered = order.machineIds.filter { it in present }.distinct()
        val orderedSet = ordered.toSet()
        return ordered + ids.filter { it !in orderedSet }
    }

    /** Moves the item at [from] to [to] (both clamped to the list); the list itself when nothing moves. */
    fun moved(ids: List<Long>, from: Int, to: Int): List<Long> {
        if (from !in ids.indices) return ids
        val target = to.coerceIn(0, ids.lastIndex)
        if (target == from) return ids
        return ids.toMutableList().apply { add(target, removeAt(from)) }
    }
}
