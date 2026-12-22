package com.boratreino.feature.today

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Today's rows can be reordered: TalkBack gets "Options", "Move up" and "Move down" as custom actions of each row, and
 * a long press that does not move still opens the row menu. Routine B in progress: Leg press (1), Leg extension (2),
 * Lat pulldown (3) and Chest press (6) are the routine rows, Seated row (4) is the one extra.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class TodayRowReorderTest {
    @get:Rule
    val compose = createComposeRule()

    private val inProgress: TodayUiState = TodaySamples.routineBInProgress.let {
        it.copy(routines = it.routines?.copy(activeId = TodaySamples.routineB.id))
    }

    private fun setToday(state: TodayUiState = inProgress, actions: TodayActions = TodayActions()) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    TodayContent(state = state, actions = actions, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    /** The row's wrapper: the merged node that holds the name and the custom actions. */
    private fun row(name: String): SemanticsNodeInteraction =
        compose.onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))

    private fun labels(name: String): List<String> =
        row(name).fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }

    private fun invoke(name: String, label: String) {
        val action = row(name).fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == label }
        compose.runOnIdle { action.action() }
    }

    // Custom actions

    @Test
    fun `the first routine row offers Options and Move down only`() {
        setToday()

        assertEquals(listOf("Options", "Move down"), labels("Leg press"))
    }

    @Test
    fun `a middle routine row offers Options, Move up and Move down`() {
        setToday()

        assertEquals(listOf("Options", "Move up", "Move down"), labels("Lat pulldown"))
    }

    @Test
    fun `the last routine row offers Options and Move up only`() {
        setToday()

        assertEquals(listOf("Options", "Move up"), labels("Chest press"))
    }

    @Test
    fun `an extra row has no Options and, alone in its list, no moves`() {
        setToday()

        assertEquals(emptyList<String>(), labels("Seated row"))
    }

    @Test
    fun `two extras offer Move down on the first and Move up on the second, never Options`() {
        val routines = requireNotNull(inProgress.routines)
        setToday(
            inProgress.copy(
                routines = routines.copy(
                    alsoThisSession = listOf(
                        SessionMachineUi(TodaySamples.seatedRow, null),
                        SessionMachineUi(TodaySamples.pullUps, null),
                    ),
                ),
            ),
        )

        assertEquals(listOf("Move down"), labels("Seated row"))
        assertEquals(listOf("Move up"), labels("Pull-ups"))
    }

    @Test
    fun `in edit mode the rows have no custom actions`() {
        setToday(inProgress.copy(editing = true))

        // With no actions the rows carry no CustomActions at all.
        row("Leg press").assertDoesNotExist()
        row("Lat pulldown").assertDoesNotExist()
        compose.onNodeWithText("Leg press").assertIsDisplayed()
    }

    // Invoking them

    @Test
    fun `Move down reports the routine order with the row one place lower`() {
        val orders = mutableListOf<List<Long>>()
        setToday(actions = TodayActions(onReorder = { orders += it }))

        invoke("Leg press", "Move down")

        assertEquals(listOf(listOf(2L, 1L, 3L, 6L)), orders)
    }

    @Test
    fun `Move up reports the routine order with the row one place higher`() {
        val orders = mutableListOf<List<Long>>()
        setToday(actions = TodayActions(onReorder = { orders += it }))

        invoke("Chest press", "Move up")

        assertEquals(listOf(listOf(1L, 2L, 6L, 3L)), orders)
    }

    @Test
    fun `Options opens the row menu`() {
        setToday()

        invoke("Lat pulldown", "Options")

        compose.onNodeWithText("Skip today").assertIsDisplayed()
        compose.onNodeWithText("Remove from routine").assertIsDisplayed()
    }

    @Test
    fun `Move down on an extra reports the extras in their new order`() {
        val orders = mutableListOf<List<Long>>()
        val routines = requireNotNull(inProgress.routines)
        setToday(
            inProgress.copy(
                routines = routines.copy(
                    alsoThisSession = listOf(
                        SessionMachineUi(TodaySamples.seatedRow, null),
                        SessionMachineUi(TodaySamples.pullUps, null),
                    ),
                ),
            ),
            TodayActions(onReorder = { orders += it }),
        )

        invoke("Seated row", "Move down")

        assertEquals(listOf(listOf(5L, 4L)), orders)
    }

    // Long press

    @Test
    fun `a long press without movement still opens the row menu and reorders nothing`() {
        val orders = mutableListOf<List<Long>>()
        setToday(actions = TodayActions(onReorder = { orders += it }))

        compose.onNode(hasClickAction() and hasText("Lat pulldown")).performTouchInput { longClick() }

        compose.onNodeWithText("Edit exercise").assertIsDisplayed()
        compose.onNodeWithText("Skip today").assertIsDisplayed()
        assertEquals(emptyList<List<Long>>(), orders)
    }

    @Test
    fun `a long press then a drag down reports the new order and opens no menu`() {
        val orders = mutableListOf<List<Long>>()
        setToday(actions = TodayActions(onReorder = { orders += it }))

        compose.onNode(hasClickAction() and hasText("Lat pulldown")).performTouchInput {
            down(center)
            advanceEventTime(1_000)
            moveBy(Offset(0f, 3_000f))
            up()
        }

        assertEquals(listOf(listOf(1L, 2L, 6L, 3L)), orders)
        compose.onNodeWithText("Edit exercise").assertDoesNotExist()
    }
}
