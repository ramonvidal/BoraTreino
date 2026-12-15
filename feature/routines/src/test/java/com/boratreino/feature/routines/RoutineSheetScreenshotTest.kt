package com.boratreino.feature.routines

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The routine sheet, both tabs, in English; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class RoutineSheetScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setSheet(state: RoutineSheetUiState, tab: SheetTab) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    RoutineSheetContent(state = state, callbacks = RoutineSheetCallbacks(), modifier = Modifier.fillMaxSize(), initialTab = tab)
                }
            }
        }
    }

    @Test
    fun `routine sheet exercises tab`() {
        setSheet(RoutineSheetSamples.sheet, SheetTab.SHEET)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/routine-sheet.png")

        compose.onNodeWithText("Leg press").assertExists()
        compose.onNodeWithText("Last: 125 kg × 10 · 125 kg × 8").assertExists()
    }

    @Test
    fun `routine sheet history tab`() {
        setSheet(RoutineSheetSamples.sheet, SheetTab.HISTORY)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/routine-sheet-history.png")

        compose.onNodeWithText("Mon, 14 Dec").assertExists()
        compose.onNodeWithText("Thu, 10 Dec").assertExists()
    }
}

/** The routine sheet, both tabs, in Baianês to check the translated text fits; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h1600dp")
class RoutineSheetPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun setSheet(state: RoutineSheetUiState, tab: SheetTab) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    RoutineSheetContent(state = state, callbacks = RoutineSheetCallbacks(), modifier = Modifier.fillMaxSize(), initialTab = tab)
                }
            }
        }
    }

    @Test
    fun `routine sheet exercises tab pt`() {
        setSheet(RoutineSheetSamples.sheet, SheetTab.SHEET)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/routine-sheet-pt.png")

        compose.onNodeWithText("Última: 125 kg × 10 · 125 kg × 8").assertExists()
        compose.onNodeWithText("SÉRIES POR GRUPO NESTA FICHA").assertExists()
    }

    @Test
    fun `routine sheet history tab pt`() {
        setSheet(RoutineSheetSamples.sheet, SheetTab.HISTORY)
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/routine-sheet-history-pt.png")

        compose.onNodeWithText("seg, 14 dez").assertExists()
        compose.onNodeWithText("52 min · 3 séries · 3,0 t").assertExists()
    }
}
