package com.boratreino.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.TodayOrder
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The order given to today's exercises, on a real preferences file. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DataStoreTodayOrderSettingsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val jobs = mutableListOf<Job>()

    private fun newDataStore(): DataStore<Preferences> {
        val job = SupervisorJob()
        jobs += job
        return PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { File(tmp.root, "today_order.preferences_pb") },
        )
    }

    @After
    fun tearDown() {
        jobs.forEach { it.cancel() }
    }

    @Test
    fun `there is no order until one is set`() = runTest {
        assertNull(DataStoreTodayOrderSettings(newDataStore()).order.first())
    }

    @Test
    fun `an order is read back as it was set`() = runTest {
        val settings = DataStoreTodayOrderSettings(newDataStore())
        val order = TodayOrder(LocalDate.of(2026, 12, 22), listOf(3L, 1L, 2L))

        settings.setOrder(order)

        assertEquals(order, settings.order.first())
    }

    @Test
    fun `a new order replaces the old one`() = runTest {
        val settings = DataStoreTodayOrderSettings(newDataStore())
        settings.setOrder(TodayOrder(LocalDate.of(2026, 12, 21), listOf(1L, 2L)))

        val newer = TodayOrder(LocalDate.of(2026, 12, 22), listOf(2L, 1L, 5L))
        settings.setOrder(newer)

        assertEquals(newer, settings.order.first())
    }

    @Test
    fun `an empty list of machines is read back empty`() = runTest {
        val settings = DataStoreTodayOrderSettings(newDataStore())
        val order = TodayOrder(LocalDate.of(2026, 12, 22), emptyList())

        settings.setOrder(order)

        assertEquals(order, settings.order.first())
    }

    @Test
    fun `a stored order survives a new settings object on the same store`() = runTest {
        val store = newDataStore()
        val order = TodayOrder(LocalDate.of(2026, 12, 22), listOf(7L, 8L))
        DataStoreTodayOrderSettings(store).setOrder(order)

        assertEquals(order, DataStoreTodayOrderSettings(store).order.first())
    }

    @Test
    fun `a date that cannot be parsed reads as no order`() = runTest {
        val store = newDataStore()
        store.edit {
            it[stringPreferencesKey("today_order_date")] = "not a date"
            it[stringPreferencesKey("today_order_ids")] = "1,2"
        }

        assertNull(DataStoreTodayOrderSettings(store).order.first())
    }

    @Test
    fun `a date without ids reads as no order`() = runTest {
        val store = newDataStore()
        store.edit { it[stringPreferencesKey("today_order_date")] = "2026-12-22" }

        assertNull(DataStoreTodayOrderSettings(store).order.first())
    }
}
