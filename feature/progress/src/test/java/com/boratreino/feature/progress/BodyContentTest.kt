package com.boratreino.feature.progress

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Body tab: the weight card with "Log weight", one tile per measure type with its own "+", the detail card of the
 * chosen tile, the proportions and the collapsed "Estimates". Weight and measures are logged from here without a keyboard.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h20000dp")
class BodyContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = BodyTabSamples.today

    private fun show(
        state: StatsUiState = BodyTabSamples.state(),
        actions: StatsActions = StatsActions(),
        fontScale: Float = 1f,
    ) {
        compose.setContent { BodyHost(state = state, actions = actions, fontScale = fontScale) }
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun present(text: String) = assertTrue(text, count(text) >= 1)

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private fun count(text: String): Int = compose.onAllNodesWithText(text).fetchSemanticsNodes().size

    private fun xOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.x

    private fun yOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun selectedChip(label: String) = compose.onNode(hasText(label) and isSelected())

    /** The tile of [name]: the first node with that name, since the detail card repeats it as its title. */
    private fun tapTile(name: String) = compose.onAllNodesWithText(name)[0].performClick()

    private val typeNames = listOf("Waist", "Hips", "Chest", "Arm", "Thigh", "Calf", "Neck")

    // The weight card

    @Test
    fun `the weight card has the label, the latest weight large and how long ago it was logged`() {
        show()

        shown("WEIGHT")
        shown("76.9")
        shown("kg")
        shown("6 days ago")
    }

    @Test
    fun `the weight card says the change in the period`() {
        show()

        compose.onNodeWithText("-3.1 kg in the period", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a steady loss shows the weekly trend next to the change`() {
        val weekly = listOf(80.0, 79.5, 79.0, 78.5, 78.0).mapIndexed { index, kg ->
            WeightEntry(today.minusDays(7L * (4 - index)), kg)
        }.reversed()
        show(BodyTabSamples.state(weights = weekly))

        shown("-2 kg in the period · Falling 0.5 kg per week")
        shown("today")
    }

    @Test
    fun `the weight card has Log weight and History`() {
        show()

        shown("Log weight")
        shown("History")
    }

    @Test
    fun `with no weight the card says so and still has Log weight`() {
        show(BodyTabSamples.state(weights = emptyList()))

        shown("No weight logged yet")
        shown("Log weight")
        notShown("History")
        notShown("kg")
        compose.onNodeWithText("days ago", substring = true).assertDoesNotExist()
    }

    @Test
    fun `Log weight opens the log sheet on Weight, at the last weight`() {
        show()

        compose.onNodeWithText("Log weight").performClick()

        shown("Log measurement")
        selectedChip("Weight").assertExists()
        present("76.9 kg")
    }

    @Test
    fun `logging an unchanged weight is two taps, Log weight and Save`() {
        val saved = mutableListOf<Double>()
        show(actions = StatsActions(onAddWeight = { saved += it }))

        compose.onNodeWithText("Log weight").performClick()
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()

        assertEquals(listOf(76.9), saved)
        notShown("Log measurement")
    }

    @Test
    fun `History opens the weight detail under the grid`() {
        show()
        notShown("Latest entries")

        compose.onNodeWithText("History").performClick()

        shown("Latest entries")
        shown("Weight")
    }

    @Test
    fun `History selects Weight even when another tile was selected`() {
        show()
        tapTile("Waist")

        compose.onNodeWithText("History").performClick()

        shown("Weight")
        assertEquals(1, count("Waist"))
    }

    // The tiles

    @Test
    fun `the grid has a Measurements label and one tile per measure type, each name once`() {
        show()

        shown("MEASUREMENTS")
        typeNames.forEach { assertEquals(it, 1, count(it)) }
    }

    @Test
    fun `each tile has a small plus that names its type`() {
        show()

        typeNames.forEach { compose.onNodeWithContentDescription("Log $it").assertIsDisplayed() }
    }

    @Test
    fun `the plus is at least 48 dp tall`() {
        show()

        compose.onNodeWithContentDescription("Log Waist").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `a tile shows the latest value in cm`() {
        show()

        shown("82.5")
        shown("104")
        shown("36.5")
        shown("38")
        compose.onAllNodesWithText("cm").assertCountEquals(4)
    }

    @Test
    fun `a type never measured shows a dash and Not measured`() {
        show()

        assertEquals(3, count("—"))
        assertEquals(3, count("Not measured"))
    }

    @Test
    fun `a tile shows the change in the period with its sign`() {
        show()

        shown("-2 cm")
        shown("+0.5 cm")
    }

    @Test
    fun `one measurement in the period says only 1 measurement`() {
        show()

        shown("only 1 measurement")
    }

    @Test
    fun `a measure with no entry in the period says so`() {
        show()

        shown("No entry in the period")
    }

    @Test
    fun `with no measurements every tile says Not measured`() {
        show(BodyTabSamples.state(measurements = emptyList()))

        assertEquals(7, count("Not measured"))
        assertEquals(7, count("—"))
    }

    @Test
    fun `the tiles are two to a row at the normal font size`() {
        show()

        assertTrue(xOf("Hips") > xOf("Waist"))
        assertEquals(yOf("Waist"), yOf("Hips"), 0.5f)
        assertTrue(yOf("Chest") > yOf("Waist"))
    }

    @Test
    fun `the tiles are one to a row at a large font size`() {
        show(fontScale = 2f)

        assertEquals(xOf("Waist"), xOf("Hips"), 0.5f)
        assertTrue(yOf("Hips") > yOf("Waist"))
    }

    // The plus of a tile opens the log sheet on its type

    @Test
    fun `the plus of the Chest tile opens the sheet on Chest, at the last chest value`() {
        show()

        compose.onNodeWithContentDescription("Log Chest").performClick()

        shown("Log measurement")
        selectedChip("Chest").assertExists()
        selectedChip("Weight").assertDoesNotExist()
        present("104 cm")
    }

    @Test
    fun `the plus of a type never measured opens the sheet on that type`() {
        show()

        compose.onNodeWithContentDescription("Log Neck").performClick()

        selectedChip("Neck").assertExists()
        present("80 cm")
    }

    @Test
    fun `the plus does not select the tile`() {
        show()

        compose.onNodeWithContentDescription("Log Chest").performClick()

        notShown("Latest entries")
    }

    @Test
    fun `logging an unchanged measure from a tile is two taps and is saved for that type`() {
        val saved = mutableListOf<Pair<MeasurementType, Double>>()
        show(actions = StatsActions(onAddMeasurement = { _, type, cm -> saved += type to cm }))

        compose.onNodeWithContentDescription("Log Chest").performClick()
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf(MeasurementType.CHEST to 104.0), saved)
    }

    // Selecting a tile

    @Test
    fun `no detail card is shown until a tile is selected`() {
        show()

        notShown("Latest entries")
    }

    @Test
    fun `selecting a tile shows the detail card under the grid, without its own chips`() {
        show()

        tapTile("Waist")

        shown("Latest entries")
        present("82.5 cm")
        assertEquals(2, count("Waist"))
        notShown("Weight")
        notShown("Measurements")
        assertTrue(yOf("Latest entries") > yOf("MEASUREMENTS"))
    }

    @Test
    fun `tapping the selected tile again hides the detail card`() {
        show()
        tapTile("Waist")

        tapTile("Waist")

        notShown("Latest entries")
        assertEquals(1, count("Waist"))
    }

    @Test
    fun `selecting another tile changes the detail card`() {
        show()
        tapTile("Waist")

        tapTile("Chest")

        assertEquals(1, count("Waist"))
        assertEquals(2, count("Chest"))
        present("104 cm")
    }

    @Test
    fun `the detail card of a type never measured says no measurements yet`() {
        show()

        tapTile("Hips")

        shown("No measurements yet")
    }

    @Test
    fun `the detail card has its own Log measurement button for the selected type`() {
        show()
        tapTile("Waist")

        compose.onAllNodesWithText("Log measurement")[0].performClick()

        selectedChip("Waist").assertExists()
        present("82.5 cm")
    }

    // Proportions and Estimates

    @Test
    fun `the proportions card sits between the grid and the estimates`() {
        val report = BodyTabSamples.state().report!!.copy(waistHip = Phase46Samples.waistHipWeekly)
        show(BodyTabSamples.state().copy(report = report))

        assertTrue(yOf("MEASUREMENTS") < yOf("Waist to hip ratio"))
        assertTrue(yOf("Waist to hip ratio") < yOf("Estimates"))
    }

    @Test
    fun `without a waist and hip series there is no proportions card`() {
        show()

        notShown("Waist to hip ratio")
    }

    @Test
    fun `the estimates row is collapsed by default, with what is inside`() {
        show()

        shown("Estimates")
        shown("Body fat · energy per day")
        notShown("Body composition")
        notShown("Daily energy")
    }

    @Test
    fun `tapping Estimates shows the body composition and the energy cards`() {
        show()

        compose.onNodeWithText("Estimates").performClick()

        shown("Body composition")
        shown("Daily energy")
    }

    @Test
    fun `tapping Estimates again hides them`() {
        show()
        compose.onNodeWithText("Estimates").performClick()

        compose.onNodeWithText("Estimates").performClick()

        notShown("Body composition")
        notShown("Daily energy")
    }

    // Where the Body tab does not depend on training

    @Test
    fun `an empty training period still has the weight card and the tiles`() {
        show(BodyTabSamples.state().copy(report = StatsSamples.empty))

        shown("Log weight")
        shown("MEASUREMENTS")
        notShown("No training in this period yet")
    }

    @Test
    fun `before the first report the tab is blank`() {
        show(StatsUiState())

        notShown("Log weight")
        notShown("MEASUREMENTS")
    }

    @Test
    fun `an old weight outside the period still shows as the latest weight`() {
        show(BodyTabSamples.state(weights = listOf(WeightEntry(LocalDate.of(2026, 1, 5), 70.0))))

        shown("70")
        shown("301 days ago")
    }
}
