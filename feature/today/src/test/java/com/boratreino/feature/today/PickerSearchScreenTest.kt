package com.boratreino.feature.today

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.StarterMachine
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The picker's search field, its Cardio group and picking without a dialog. Checked through what is shown. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class PickerSearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val spinning = Machine(41L, "Spinning", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, null, null, false)
    private val treadmill = StarterMachine("Treadmill", MuscleGroup.CARDIO, MachineKind.CARDIO, 1.0, "Esteira")

    private val loaded = PickerUiState(
        loaded = true,
        recent = listOf(TodaySamples.latPulldown, TodaySamples.legPress),
        cardio = listOf(spinning),
        cardioStarters = listOf(treadmill),
        groups = listOf(
            MachineGroup(MuscleGroup.LEGS, listOf(TodaySamples.legExtension)),
            MachineGroup(MuscleGroup.CHEST, listOf(TodaySamples.chestPress)),
        ),
        starterGroups = TodaySamples.startersNotAdded(),
    )

    private fun show(state: PickerUiState = loaded, actions: PickerActions = PickerActions()) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    PickerContent(state = state, actions = actions, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    /** The picker with its own state: typing filters the own machines the way the view model does. */
    private fun showFiltering() {
        compose.setContent {
            BoraTreinoTheme {
                var query by remember { mutableStateOf("") }
                val shown = loaded.copy(
                    query = query,
                    recent = filterMachinesByName(loaded.recent, query),
                    cardio = filterMachinesByName(loaded.cardio, query),
                    cardioStarters = filterStartersByName(loaded.cardioStarters, query),
                    groups = loaded.groups.map { it.copy(machines = filterMachinesByName(it.machines, query)) }
                        .filter { it.machines.isNotEmpty() },
                )
                Surface(Modifier.fillMaxSize()) {
                    PickerContent(state = shown, actions = PickerActions(onQueryChange = { query = it }), modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    private fun top(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top

    // The search field

    @Test
    fun `the picker has a Search exercises field`() {
        show()

        compose.onNodeWithText("Search exercises").assertExists()
    }

    @Test
    fun `the field is not focused when the picker opens`() {
        show()

        compose.onNode(hasSetTextAction()).assertIsNotFocused()
    }

    @Test
    fun `typing reports the query`() {
        val typed = mutableListOf<String>()
        show(actions = PickerActions(onQueryChange = { typed += it }))

        compose.onNode(hasSetTextAction()).performTextInput("spin")

        assertEquals("spin", typed.last())
    }

    @Test
    fun `typing spin leaves Spinning and hides the other exercises`() {
        showFiltering()

        compose.onNode(hasSetTextAction()).performTextInput("spin")

        compose.onNodeWithText("Spinning").assertExists()
        compose.onNodeWithText("Lat pulldown").assertDoesNotExist()
        compose.onNodeWithText("Leg extension").assertDoesNotExist()
        compose.onNodeWithText("Treadmill").assertDoesNotExist()
    }

    @Test
    fun `a query with no match shows no exercise`() {
        showFiltering()

        compose.onNode(hasSetTextAction()).performTextInput("zzz")

        compose.onNodeWithText("Spinning").assertDoesNotExist()
        compose.onNodeWithText("Chest press").assertDoesNotExist()
    }

    // Cardio

    @Test
    fun `the Cardio header comes right after Recent and before the muscle groups`() {
        show()

        val recent = top("Recent")
        val cardio = top("Cardio")
        val chest = top("Chest")
        assertTrue("Cardio below Recent", cardio > recent)
        assertTrue("Cardio above the muscle groups", cardio < chest)
        assertTrue("the last recent exercise above Cardio", top("Leg press") < cardio)
    }

    @Test
    fun `Cardio lists the own cardio machine and the library ones`() {
        show()

        compose.onNodeWithText("Spinning").assertExists()
        compose.onNodeWithText("Treadmill").assertExists()
        assertTrue(top("Spinning") < top("Treadmill"))
    }

    @Test
    fun `without cardio there is no Cardio header`() {
        show(loaded.copy(cardio = emptyList(), cardioStarters = emptyList()))

        compose.onNodeWithText("Cardio").assertDoesNotExist()
    }

    // Picking

    @Test
    fun `picking an exercise opens it at once and shows no dialog`() {
        val opened = mutableListOf<Long>()
        show(actions = PickerActions(onOpenMachine = { opened += it }))

        compose.onNodeWithText("Leg extension").performClick()

        assertEquals(listOf(TodaySamples.legExtension.id), opened)
        compose.onNode(isDialog()).assertDoesNotExist()
        compose.onNodeWithText("Just today").assertDoesNotExist()
        compose.onNodeWithText("Add to routine").assertDoesNotExist()
    }

    @Test
    fun `picking a cardio machine opens it`() {
        val opened = mutableListOf<Long>()
        show(actions = PickerActions(onOpenMachine = { opened += it }))

        compose.onNodeWithText("Spinning").performClick()

        assertEquals(listOf(spinning.id), opened)
    }

    @Test
    fun `picking a library cardio exercise adds it`() {
        val added = mutableListOf<StarterMachine>()
        show(actions = PickerActions(onAddStarter = { added += it }))

        compose.onNodeWithText("Treadmill").performClick()

        assertEquals(listOf(treadmill), added)
    }
}
