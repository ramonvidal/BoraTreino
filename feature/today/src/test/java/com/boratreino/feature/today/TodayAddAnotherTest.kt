package com.boratreino.feature.today

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The hero's "Add" next to "Finish training", and "Another workout or class" once the routine is finished.
 * Checked through what is shown and which action each tap reports.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class TodayAddAnotherTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setToday(state: TodayUiState, actions: TodayActions = TodayActions()) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    TodayContent(state = state, actions = actions, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    private fun button(text: String) = compose.onNode(hasClickAction() and hasText(text))

    /** Routine B finished and its session closed: every row done, no session, the hero offers "Another". */
    private val finished: TodayUiState = TodaySamples.routineBInProgress.let { state ->
        val routines = requireNotNull(state.routines)
        state.copy(
            session = null,
            heroPrimary = HeroAction.ANOTHER,
            nextExerciseId = null,
            routines = routines.copy(
                machines = routines.machines.map { it.copy(done = true, highlighted = false, setCount = it.target.targetSets) },
                alsoThisSession = emptyList(),
            ),
        )
    }

    // "Add" in the hero row

    @Test
    fun `an open session shows Add next to Finish training`() {
        setToday(TodaySamples.routineBInProgress)

        button("Add").assertExists()
        button("Finish training").assertExists()
    }

    @Test
    fun `before the first set the hero row has Add and no Finish training`() {
        setToday(TodaySamples.routineBNotStarted)

        button("Add").assertExists()
        compose.onNodeWithText("Finish training").assertDoesNotExist()
    }

    @Test
    fun `Add opens the picker through onAddMachine`() {
        var added = 0
        setToday(TodaySamples.routineBInProgress, TodayActions(onAddMachine = { added++ }))

        button("Add").performClick()

        assertEquals(1, added)
    }

    @Test
    fun `Add does not finish the training or open an exercise`() {
        var done = 0
        val opened = mutableListOf<Long>()
        setToday(TodaySamples.routineBInProgress, TodayActions(onDone = { done++ }, onOpenMachine = { opened += it }))

        button("Add").performClick()

        assertEquals(0, done)
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun `when the big button already adds there is no second Add`() {
        val adding = TodaySamples.routineBNotStarted.copy(heroPrimary = HeroAction.ADD, nextExerciseId = null)
        setToday(adding)

        // The big button and the link at the end of the list both read "Add exercise"; the quiet "Add" is absent.
        compose.onAllNodesWithText("Add exercise").assertCountEquals(2)
        compose.onNodeWithText("Add").assertDoesNotExist()
    }

    // Another workout or class

    @Test
    fun `a finished routine with no session offers Another workout or class`() {
        setToday(finished)

        button("Another workout or class").assertExists()
        compose.onNodeWithText("Finish training").assertDoesNotExist()
    }

    @Test
    fun `Another workout or class reports onAnother and nothing else`() {
        var another = 0
        var added = 0
        setToday(finished, TodayActions(onAnother = { another++ }, onAddMachine = { added++ }))

        button("Another workout or class").performClick()

        assertEquals(1, another)
        assertEquals(0, added)
    }

    @Test
    fun `a finished routine still has the quiet Add`() {
        var added = 0
        setToday(finished, TodayActions(onAddMachine = { added++ }))

        button("Add").performClick()

        assertEquals(1, added)
    }

    @Test
    fun `an unfinished routine does not offer Another workout or class`() {
        setToday(TodaySamples.routineBInProgress)

        compose.onNodeWithText("Another workout or class").assertDoesNotExist()
    }

    @Test
    fun `a rest day offers Another workout or class quietly`() {
        var another = 0
        setToday(TodaySamples.restDay, TodayActions(onAnother = { another++ }))

        button("Another workout or class").performClick()

        assertEquals(1, another)
    }
}
