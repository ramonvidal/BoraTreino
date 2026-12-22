package com.boratreino.core.settings

import com.boratreino.core.model.TodayOrder
import kotlinx.coroutines.flow.Flow

/** The order the owner gave today's exercises; it belongs to one date and is ignored on any other day. */
interface TodayOrderSettings {
    /** The stored order; null when none was saved. The reader decides whether its date is today. */
    val order: Flow<TodayOrder?>

    suspend fun setOrder(order: TodayOrder)
}
