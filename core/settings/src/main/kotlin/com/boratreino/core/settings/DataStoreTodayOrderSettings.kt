package com.boratreino.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.boratreino.core.model.TodayOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal class DataStoreTodayOrderSettings(
    private val dataStore: DataStore<Preferences>,
) : TodayOrderSettings {

    override val order: Flow<TodayOrder?> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> parse(prefs[DATE], prefs[IDS]) }
        .distinctUntilChanged()

    override suspend fun setOrder(order: TodayOrder) {
        dataStore.edit { prefs ->
            prefs[DATE] = order.date.toString()
            prefs[IDS] = order.machineIds.joinToString(",")
        }
    }

    private fun parse(date: String?, ids: String?): TodayOrder? {
        if (date == null || ids == null) return null
        val day = try {
            LocalDate.parse(date)
        } catch (_: DateTimeParseException) {
            return null
        }
        return TodayOrder(day, ids.split(',').mapNotNull { it.toLongOrNull() })
    }

    private companion object {
        val DATE = stringPreferencesKey("today_order_date")
        val IDS = stringPreferencesKey("today_order_ids")
    }
}
