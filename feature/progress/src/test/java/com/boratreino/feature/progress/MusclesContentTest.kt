package com.boratreino.feature.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Muscles tab: the sets card first, then the weekly volume and the balance, with its empty and one week states. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h20000dp")
class MusclesContentTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(state: StatsUiState = StatsSamples.state(), actions: StatsActions = StatsActions()) {
        compose.setContent { MusclesHost(state = state, actions = actions) }
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private fun shownSomewhere(text: String) =
        assertTrue("$text is not shown", compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty())

    private fun yOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    @Test
    fun `the tab shows the sets card first, then the weekly volume`() {
        show()

        shown("Sets per muscle group")
        shown("Weekly volume")
        assertTrue(yOf("Sets per muscle group") < yOf("Weekly volume"))
    }

    @Test
    fun `the balance card comes after the weekly volume when a pair has sets`() {
        show(StatsSamples.state(StatsSamples.full.copy(balance = BodyInsightSamples.balance)))

        assertTrue(yOf("Weekly volume") < yOf("Balance between opposites"))
    }

    @Test
    fun `the tab has none of the cards of the other tabs`() {
        show(StatsSamples.state(StatsSamples.fullWithTrends))

        notShown("Records")
        notShown("Rep ranges")
        notShown("Trends by exercise")
        notShown("Estimates")
        notShown("YOUR BODY")
        notShown("Days since each muscle group was trained")
    }

    @Test
    fun `the rows say how long ago each group was trained`() {
        show()

        shown("Legs · today")
        shown("Chest · 2 days ago")
        shown("Arms · yesterday")
        shown("Core · 30 days ago")
    }

    @Test
    fun `Bars and Map are at the top of the sets card and the map is on the same tab`() {
        show()

        shown("Bars")
        shown("Map")
        compose.onNodeWithText("Map").performClick()

        shown("Body map")
        shown("Weekly volume")
    }

    @Test
    fun `a tap on a group opens its exercises and a tap on an exercise opens it`() {
        var opened: Long? = null
        show(actions = StatsActions(onOpenMachine = { opened = it }))

        compose.onAllNodesWithText("10 sets")[0].performClick()
        compose.onNodeWithText("Leg extension").performClick()

        assertEquals(9L, opened)
    }

    // Volume

    @Test
    fun `the volume chart description says one week in the singular`() {
        show(StatsSamples.state(StatsSamples.oneWeek))

        compose.onNodeWithContentDescription("Weekly volume over 1 week: 7.8 t in total, best week 7.8 t").assertIsDisplayed()
    }

    @Test
    fun `the volume chart description says the weeks in the plural`() {
        show()

        compose.onNodeWithContentDescription("Weekly volume over 13 weeks:", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Weekly volume over 1 week:", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the volume legend shows tonnes with one decimal and kilograms below a tonne`() {
        show()

        shownSomewhere("12.4 t")
        shownSomewhere("8.2 t")
        shownSomewhere("850 kg")
    }

    @Test
    fun `the weekly volume card labels its last block, never This week`() {
        show()

        notShown("This week")
    }

    // Empty periods

    @Test
    fun `an empty period shows only the friendly card`() {
        show(StatsSamples.state(StatsSamples.empty))

        shown("No training in this period yet")
        notShown("Sets per muscle group")
        notShown("Weekly volume")
    }

    @Test
    fun `an empty one week period shows the friendly card and no muscle card`() {
        show(StatsSamples.state(StatsSamples.oneWeekEmpty))

        shown("No training in this period yet")
        notShown("Sets per muscle group")
    }

    @Test
    fun `a cardio only period has the sets card but no weekly volume`() {
        show(StatsSamples.state(StatsSamples.cardioOnly))

        shown("Sets per muscle group")
        notShown("Weekly volume")
        notShown("No training in this period yet")
    }

    @Test
    fun `before the first report the tab is blank`() {
        show(StatsUiState())

        notShown("Sets per muscle group")
        notShown("No training in this period yet")
    }
}
