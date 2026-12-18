package com.boratreino.feature.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Logging a measurement that looks unlikely: the owner is asked first and the value is saved only on Save. Every
 * path asks: the Body tab (tile "+", "Log weight") and the Summary tab ("+ Weight", "+ Measurement"), which used to skip it.
 * Chest was 108 cm; 36 taps of minus (half a centimetre each) make 90 cm, which is more than 15 % away.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h6000dp")
class UnlikelyMeasurementTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = StatsSamples.today
    private val saved = mutableListOf<Triple<LocalDate, MeasurementType, Double>>()

    private fun show() {
        val state = StatsSamples.state().copy(
            measurements = listOf(BodyMeasurement(id = 1, date = today.minusDays(3), type = MeasurementType.CHEST, valueCm = 108.0)),
        )
        compose.setContent {
            BodyHost(
                state = state,
                actions = StatsActions(onAddMeasurement = { date, type, cm -> saved += Triple(date, type, cm) }),
            )
        }
    }

    private fun tapMinus(times: Int) = repeat(times) {
        compose.onNodeWithContentDescription("Decrease Value in cm").performClick()
    }

    /** Opens the log sheet from the chest tile's "+", which starts at the last chest value. */
    private fun openSheet() {
        compose.onNodeWithContentDescription("Log Chest").performClick()
    }

    /** Opens the log sheet from the weight card's "Log weight". */
    private fun openWeightSheet() {
        compose.onNodeWithText("Log weight").performClick()
    }

    private fun dialogButton(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    @Test
    fun `a chest value far from the last one asks before it is saved`() {
        show()
        openSheet()
        tapMinus(36)

        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Save this value?").assertIsDisplayed()
        compose.onNodeWithText("Save 90 cm for chest? Your last was 108 cm.").assertExists()
        assertEquals(emptyList<Triple<LocalDate, MeasurementType, Double>>(), saved)
    }

    @Test
    fun `the owner's save of the unlikely value saves it`() {
        show()
        openSheet()
        tapMinus(36)
        compose.onNodeWithText("Save").performClick()

        // The sheet's Save is still there under the question (both windows count as dialogs): the question is the
        // newest window, so its Save is the last match.
        compose.onAllNodesWithText("Save").onLast().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(listOf(MeasurementType.CHEST to 90.0), saved.map { it.second to it.third })
        notShown("Save this value?")
    }

    @Test
    fun `cancelling the unlikely value saves nothing and closes the question`() {
        show()
        openSheet()
        tapMinus(36)
        compose.onNodeWithText("Save").performClick()

        dialogButton("Cancel").performClick()

        assertEquals(emptyList<Triple<LocalDate, MeasurementType, Double>>(), saved)
        notShown("Save this value?")
    }

    @Test
    fun `a value close to the last one is saved without asking`() {
        show()
        openSheet()
        tapMinus(1)

        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf(MeasurementType.CHEST to 107.5), saved.map { it.second to it.third })
        notShown("Save this value?")
    }

    // Weight

    private val savedWeights = mutableListOf<Double>()

    /** The newest weight is 80 kg three days ago; the sheet opens on Weight. */
    private fun showWeight() {
        val state = StatsSamples.state().copy(
            weights = listOf(WeightEntry(today.minusDays(3), 80.0)),
        )
        compose.setContent {
            BodyHost(
                state = state,
                actions = StatsActions(onAddWeight = { savedWeights += it }),
            )
        }
    }

    private fun tapWeightPlus(times: Int) = repeat(times) {
        compose.onNodeWithContentDescription("Increase Value in kg").performClick()
    }

    @Test
    fun `a weight far from the last one asks before it is saved`() {
        showWeight()
        openWeightSheet()
        tapWeightPlus(80)

        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Save this value?").assertIsDisplayed()
        compose.onNodeWithText("Save 88 kg for weight? Your last was 80 kg.").assertExists()
        assertEquals(emptyList<Double>(), savedWeights)
    }

    @Test
    fun `the owner's save of the unlikely weight saves it`() {
        showWeight()
        openWeightSheet()
        tapWeightPlus(80)
        compose.onNodeWithText("Save").performClick()

        compose.onAllNodesWithText("Save").onLast().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(listOf(88.0), savedWeights)
        notShown("Save this value?")
    }

    @Test
    fun `cancelling the unlikely weight saves nothing`() {
        showWeight()
        openWeightSheet()
        tapWeightPlus(80)
        compose.onNodeWithText("Save").performClick()

        dialogButton("Cancel").performClick()

        assertEquals(emptyList<Double>(), savedWeights)
        notShown("Save this value?")
    }

    @Test
    fun `a weight close to the last one is saved without asking`() {
        showWeight()
        openWeightSheet()
        tapWeightPlus(1)

        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf(80.1), savedWeights)
        notShown("Save this value?")
    }

    // The Summary path: "+ Weight" and "+ Measurement" ask too, as every tab does (it used to skip the check)

    private fun showSummary(state: StatsUiState, actions: StatsActions) {
        compose.setContent { SummaryHost(state = state, actions = actions) }
    }

    @Test
    fun `the Summary weight far from the last one asks before it is saved`() {
        showSummary(
            StatsSamples.state().copy(weights = listOf(WeightEntry(today.minusDays(3), 80.0))),
            StatsActions(onAddWeight = { savedWeights += it }),
        )
        compose.onNodeWithText("Weight").performClick()
        tapWeightPlus(80)

        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Save this value?").assertIsDisplayed()
        compose.onNodeWithText("Save 88 kg for weight? Your last was 80 kg.").assertExists()
        assertEquals(emptyList<Double>(), savedWeights)
    }

    @Test
    fun `the Summary weight is saved once the owner confirms`() {
        showSummary(
            StatsSamples.state().copy(weights = listOf(WeightEntry(today.minusDays(3), 80.0))),
            StatsActions(onAddWeight = { savedWeights += it }),
        )
        compose.onNodeWithText("Weight").performClick()
        tapWeightPlus(80)
        compose.onNodeWithText("Save").performClick()

        compose.onAllNodesWithText("Save").onLast().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()

        assertEquals(listOf(88.0), savedWeights)
    }

    @Test
    fun `the Summary measurement far from the last one asks before it is saved`() {
        showSummary(
            StatsSamples.state().copy(
                measurements = listOf(BodyMeasurement(id = 1, date = today.minusDays(3), type = MeasurementType.CHEST, valueCm = 108.0)),
            ),
            StatsActions(onAddMeasurement = { date, type, cm -> saved += Triple(date, type, cm) }),
        )
        compose.onNodeWithText("Measurement").performClick()
        tapMinus(36)

        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Save this value?").assertIsDisplayed()
        compose.onNodeWithText("Save 90 cm for chest? Your last was 108 cm.").assertExists()
        assertEquals(emptyList<Triple<LocalDate, MeasurementType, Double>>(), saved)
    }

    @Test
    fun `the Summary measurement close to the last one is saved without asking`() {
        showSummary(
            StatsSamples.state().copy(
                measurements = listOf(BodyMeasurement(id = 1, date = today.minusDays(3), type = MeasurementType.CHEST, valueCm = 108.0)),
            ),
            StatsActions(onAddMeasurement = { date, type, cm -> saved += Triple(date, type, cm) }),
        )
        compose.onNodeWithText("Measurement").performClick()

        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf(MeasurementType.CHEST to 108.0), saved.map { it.second to it.third })
        notShown("Save this value?")
    }
}
