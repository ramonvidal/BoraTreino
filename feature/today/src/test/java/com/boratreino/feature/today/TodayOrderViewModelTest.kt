package com.boratreino.feature.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.TodayOrder
import com.boratreino.core.settings.TodayOrderSettings
import com.boratreino.core.testing.StubRoutineRepository
import com.boratreino.core.testing.StubTodayOrderSettings
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The drop: today's order is stored, the snackbar event follows, and "Save to routine" writes the routine. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TodayOrderViewModelTest {
    private val today = LocalDate.of(2026, 11, 5)

    private class RecordingRoutines : StubRoutineRepository() {
        val reordered = mutableListOf<Pair<Long, List<Long>>>()
        var failWith: Exception? = null

        override suspend fun reorder(routineId: Long, machineIds: List<Long>) {
            failWith?.let { throw it }
            reordered += routineId to machineIds
        }
    }

    private class FailingOrderSettings : TodayOrderSettings {
        override val order = flowOf<TodayOrder?>(null)
        override suspend fun setOrder(order: TodayOrder) {
            throw IllegalStateException("disk full")
        }
    }

    private lateinit var settings: StubTodayOrderSettings
    private lateinit var routines: RecordingRoutines
    private lateinit var viewModel: TodayOrderViewModel

    // Routine B in progress: rows 1, 2, 3, 6 (routine id 2) and the extra 4.
    private val shown = requireNotNull(TodaySamples.routineBInProgress.routines).copy(activeId = 2L)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        settings = StubTodayOrderSettings()
        routines = RecordingRoutines()
        viewModel = TodayOrderViewModel(settings, routines, TodayTestClock)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `reordering the routine rows stores the whole order for today`() = runTest {
        viewModel.reorder(shown, listOf(3L, 1L, 2L, 6L))

        assertEquals(TodayOrder(today, listOf(3L, 1L, 2L, 6L, 4L)), settings.saved)
    }

    @Test
    fun `reordering the routine rows reports the routine and its new order`() = runTest {
        viewModel.reorder(shown, listOf(3L, 1L, 2L, 6L))

        assertEquals(OrderEvent.Changed(2L, listOf(3L, 1L, 2L, 6L)), viewModel.events.first())
    }

    @Test
    fun `reordering only the extras keeps the routine rows first and offers no routine`() = runTest {
        val twoExtras = shown.copy(
            alsoThisSession = listOf(
                SessionMachineUi(TodaySamples.seatedRow, null),
                SessionMachineUi(TodaySamples.pullUps, null),
            ),
        )

        viewModel.reorder(twoExtras, listOf(5L, 4L))

        assertEquals(TodayOrder(today, listOf(1L, 2L, 3L, 6L, 5L, 4L)), settings.saved)
        assertEquals(OrderEvent.Changed(null, emptyList()), viewModel.events.first())
    }

    @Test
    fun `reordering without rows on screen stores nothing`() = runTest {
        viewModel.reorder(null, listOf(1L, 2L))

        assertNull(settings.saved)
    }

    @Test
    fun `reordering to an empty list stores nothing`() = runTest {
        viewModel.reorder(shown, emptyList())

        assertNull(settings.saved)
    }

    @Test
    fun `reordering does not touch the routine itself`() = runTest {
        viewModel.reorder(shown, listOf(3L, 1L, 2L, 6L))

        assertEquals(emptyList<Pair<Long, List<Long>>>(), routines.reordered)
    }

    @Test
    fun `saveToRoutine writes the order into the routine`() = runTest {
        viewModel.saveToRoutine(2L, listOf(3L, 1L, 2L, 6L))

        assertEquals(listOf(2L to listOf(3L, 1L, 2L, 6L)), routines.reordered)
    }

    @Test
    fun `a failure while saving the order is reported`() = runTest {
        viewModel = TodayOrderViewModel(FailingOrderSettings(), routines, TodayTestClock)

        viewModel.reorder(shown, listOf(3L, 1L, 2L, 6L))

        assertEquals(OrderEvent.Failed, viewModel.events.first())
    }

    @Test
    fun `a failure while saving to the routine is reported`() = runTest {
        routines.failWith = IllegalStateException("gone")

        viewModel.saveToRoutine(2L, listOf(1L))

        assertEquals(OrderEvent.Failed, viewModel.events.first())
    }
}
