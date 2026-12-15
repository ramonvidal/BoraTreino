package com.boratreino.feature.routines

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The routine sheet's two tabs in English: what each shows, and what the taps call. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class RoutineSheetContentTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setSheet(
        state: RoutineSheetUiState,
        callbacks: RoutineSheetCallbacks = RoutineSheetCallbacks(),
        tab: SheetTab? = null,
    ) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    RoutineSheetContent(state = state, callbacks = callbacks, modifier = Modifier.fillMaxSize(), initialTab = tab)
                }
            }
        }
    }

    @Test
    fun `the sheet tab numbers the exercises and shows each target`() {
        setSheet(RoutineSheetSamples.sheet, tab = SheetTab.SHEET)

        compose.onNodeWithText("01").assertExists()
        compose.onNodeWithText("02").assertExists()
        compose.onNodeWithText("Leg press").assertExists()
        compose.onNodeWithText("Lat pulldown").assertExists()
        compose.onNodeWithText("3 × 8–12").assertExists()
        compose.onNodeWithText("4 × 10").assertExists()
    }

    @Test
    fun `the last line shows only for an exercise done before`() {
        setSheet(RoutineSheetSamples.sheet, tab = SheetTab.SHEET)

        compose.onNodeWithText("Last: 125 kg × 10 · 125 kg × 8").assertExists()
        compose.onAllNodes(hasText("Last:", substring = true)).assertCountEquals(1)
    }

    @Test
    fun `the sets per group block lists each group with its sets`() {
        setSheet(RoutineSheetSamples.sheet, tab = SheetTab.SHEET)

        compose.onNodeWithText("SETS PER MUSCLE GROUP IN THIS SHEET").assertExists()
        compose.onNodeWithText("4 sets").assertExists()
        compose.onNodeWithText("3 sets").assertExists()
    }

    @Test
    fun `the header counts the exercises and gives the last date`() {
        setSheet(RoutineSheetSamples.sheet, tab = SheetTab.SHEET)

        compose.onNodeWithText("2 exercises", substring = true).assertExists()
        compose.onNodeWithText("last: Mon, 14 Dec", substring = true).assertExists()
    }

    @Test
    fun `the history tab shows a block per session with its date and sets`() {
        setSheet(RoutineSheetSamples.sheet, tab = SheetTab.HISTORY)

        compose.onNodeWithText("Mon, 14 Dec").assertExists()
        compose.onNodeWithText("Thu, 10 Dec").assertExists()
        compose.onNodeWithText("52 min · 3 sets · 3.0 t").assertExists()
        compose.onNodeWithText("45 min · 2 sets · 0.9 t").assertExists()
        compose.onAllNodesWithText("Leg press").assertCountEquals(2)
        compose.onNodeWithText("60 kg × 12").assertExists()
    }

    @Test
    fun `the record sets are in the history block`() {
        setSheet(RoutineSheetSamples.sheet, tab = SheetTab.HISTORY)

        compose.onNodeWithText("125 kg × 10 · 125 kg × 8").assertExists()
        compose.onNodeWithText("80 kg × 6 · 80 kg × 5").assertExists()
    }

    @Test
    fun `the chips switch between the sheet and the history`() {
        setSheet(RoutineSheetSamples.sheet, tab = SheetTab.SHEET)
        compose.onNodeWithText("Thu, 10 Dec").assertDoesNotExist()

        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Thu, 10 Dec").assertExists()
        compose.onNodeWithText("done 2 times", substring = true).assertExists()

        compose.onNodeWithText("Sheet").performClick()
        compose.onNodeWithText("Thu, 10 Dec").assertDoesNotExist()
    }

    @Test
    fun `tapping a history block opens its session`() {
        val opened = mutableListOf<Long>()
        setSheet(
            RoutineSheetSamples.sheet,
            RoutineSheetCallbacks(onOpenSession = { opened += it }),
            tab = SheetTab.HISTORY,
        )

        compose.onNodeWithText("Thu, 10 Dec").performClick()
        compose.onNodeWithText("Mon, 14 Dec").performClick()

        assertEquals(listOf(10L, 11L), opened)
    }

    @Test
    fun `the pencil calls onEdit`() {
        var edits = 0
        setSheet(RoutineSheetSamples.sheet, RoutineSheetCallbacks(onEdit = { edits++ }), tab = SheetTab.SHEET)

        compose.onNodeWithContentDescription("Edit routine").performClick()

        assertEquals(1, edits)
    }

    @Test
    fun `a routine never done says so on the history tab`() {
        setSheet(RoutineSheetSamples.neverDone, tab = SheetTab.HISTORY)

        compose.onNodeWithText(
            "No finished session of this routine yet. Once you train it, it shows up here.",
        ).assertExists()
        compose.onNodeWithText("Leg press").assertDoesNotExist()
    }
}
