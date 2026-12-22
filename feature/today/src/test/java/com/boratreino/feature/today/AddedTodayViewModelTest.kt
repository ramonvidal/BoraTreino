package com.boratreino.feature.today

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.testing.StubRoutineRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The machine screen's "Added for today" offer: shown once, and "Add to routine" puts the machine in the routine. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AddedTodayViewModelTest {
    private class RecordingRoutines : StubRoutineRepository() {
        val added = mutableListOf<Pair<Long, Long>>()

        override suspend fun addMachine(routineId: Long, machineId: Long) {
            added += routineId to machineId
        }
    }

    private lateinit var routines: RecordingRoutines

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        routines = RecordingRoutines()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(machineId: Long? = 7L, offer: Long? = 2L): AddedTodayViewModel {
        val args = mutableMapOf<String, Any?>()
        machineId?.let { args[MACHINE_ID_ARG] = it }
        offer?.let { args[OFFER_ROUTINE_ARG] = it }
        return AddedTodayViewModel(SavedStateHandle(args), routines)
    }

    @Test
    fun `the offer is taken once`() {
        val vm = viewModel()

        assertTrue(vm.takeOffer())
        assertFalse(vm.takeOffer())
    }

    @Test
    fun `there is no offer when the route has none`() {
        assertFalse(viewModel(offer = NO_OFFER).takeOffer())
        assertFalse(viewModel(offer = null).takeOffer())
    }

    @Test
    fun `there is no offer without a machine`() {
        assertFalse(viewModel(machineId = null).takeOffer())
    }

    @Test
    fun `a screen that was shown already does not offer again`() {
        val handle = SavedStateHandle(mapOf(MACHINE_ID_ARG to 7L, OFFER_ROUTINE_ARG to 2L))

        assertTrue(AddedTodayViewModel(handle, routines).takeOffer())
        assertFalse(AddedTodayViewModel(handle, routines).takeOffer())
    }

    @Test
    fun `addToRoutine adds the machine to the offered routine`() = runTest {
        viewModel().addToRoutine()

        assertEquals(listOf(2L to 7L), routines.added)
    }

    @Test
    fun `addToRoutine without an offer adds nothing`() = runTest {
        viewModel(offer = NO_OFFER).addToRoutine()

        assertEquals(emptyList<Pair<Long, Long>>(), routines.added)
    }
}
