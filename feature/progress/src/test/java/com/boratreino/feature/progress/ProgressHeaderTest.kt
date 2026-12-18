package com.boratreino.feature.progress

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.StatsPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Progress header: the title, the period pill (on every tab) and sheet, and the four tabs. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h6000dp")
class ProgressHeaderTest {
    @get:Rule
    val compose = createComposeRule()

    private fun showHeader(
        page: ProgressPage = ProgressPage.SUMMARY,
        period: StatsPeriod = StatsPeriod.THREE_MONTHS,
        onPage: (ProgressPage) -> Unit = {},
        onPeriod: (StatsPeriod) -> Unit = {},
    ) {
        compose.setContent {
            StatsScreenHost {
                ProgressHeader(
                    page = page,
                    onPage = onPage,
                    period = period,
                    onPeriod = onPeriod,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    private fun showSheet(selected: StatsPeriod = StatsPeriod.THREE_MONTHS, onSelect: (StatsPeriod) -> Unit = {}) {
        compose.setContent { StatsCardHost { PeriodSheetContent(selected, onSelect) } }
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private fun xOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.x

    private fun yOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    private fun periodPill(label: String) = compose.onNodeWithContentDescription("Period: $label")

    // The title and the tabs

    @Test
    fun `the header has the Progress title`() {
        showHeader()

        shown("Progress")
    }

    @Test
    fun `the four tabs are Summary, Muscles, Strength and Body`() {
        showHeader()

        shown("Summary")
        shown("Muscles")
        shown("Strength")
        shown("Body")
    }

    @Test
    fun `the tabs are in one row, in the order of the spec`() {
        showHeader()

        assertTrue(xOf("Summary") < xOf("Muscles"))
        assertTrue(xOf("Muscles") < xOf("Strength"))
        assertTrue(xOf("Strength") < xOf("Body"))
        assertEquals(yOf("Summary"), yOf("Muscles"), 0.5f)
        assertEquals(yOf("Summary"), yOf("Strength"), 0.5f)
        assertEquals(yOf("Summary"), yOf("Body"), 0.5f)
    }

    @Test
    fun `the tabs share the row by label length, so a longer label gets a wider tab`() {
        showHeader()

        val width = { label: String -> compose.onNodeWithText(label).fetchSemanticsNode().size.width }
        assertTrue(width("Strength") > width("Body"))
        assertTrue(width("Summary") > width("Body"))
    }

    @Test
    fun `each tab is at least 40 dp tall`() {
        showHeader()

        listOf("Summary", "Muscles", "Strength", "Body").forEach { compose.onNodeWithText(it).assertHeightIsAtLeast(40.dp) }
    }

    @Test
    fun `only the chosen tab is selected`() {
        val labels = mapOf(
            ProgressPage.SUMMARY to "Summary",
            ProgressPage.MUSCLES to "Muscles",
            ProgressPage.STRENGTH to "Strength",
            ProgressPage.BODY to "Body",
        )
        var page by mutableStateOf(ProgressPage.SUMMARY)
        compose.setContent {
            StatsScreenHost { ProgressHeader(page = page, onPage = {}, period = StatsPeriod.THREE_MONTHS, onPeriod = {}) }
        }

        ProgressPage.entries.forEach { chosen ->
            page = chosen
            compose.waitForIdle()
            labels.forEach { (tab, label) ->
                if (tab == chosen) {
                    compose.onNodeWithText(label).assertIsSelected()
                } else {
                    compose.onNodeWithText(label).assertIsNotSelected()
                }
            }
        }
    }

    @Test
    fun `tapping each tab reports its page`() {
        val asked = mutableListOf<ProgressPage>()
        showHeader(page = ProgressPage.SUMMARY, onPage = { asked += it })

        compose.onNodeWithText("Muscles").performClick()
        compose.onNodeWithText("Strength").performClick()
        compose.onNodeWithText("Body").performClick()
        compose.onNodeWithText("Summary").performClick()

        assertEquals(
            listOf(ProgressPage.MUSCLES, ProgressPage.STRENGTH, ProgressPage.BODY, ProgressPage.SUMMARY),
            asked,
        )
    }

    // The period pill

    @Test
    fun `the period pill is shown on every tab`() {
        var page by mutableStateOf(ProgressPage.SUMMARY)
        compose.setContent {
            StatsScreenHost { ProgressHeader(page = page, onPage = {}, period = StatsPeriod.THREE_MONTHS, onPeriod = {}) }
        }

        ProgressPage.entries.forEach { chosen ->
            page = chosen
            compose.waitForIdle()
            periodPill("3 months").assertIsDisplayed()
        }
    }

    @Test
    fun `the period pill label follows the period`() {
        showHeader(period = StatsPeriod.ONE_YEAR)

        periodPill("1 year").assertIsDisplayed()
        shown("1 year")
        notShown("3 months")
    }

    @Test
    fun `the period pill says one week for the one week period`() {
        showHeader(period = StatsPeriod.ONE_WEEK)

        periodPill("1 week").assertIsDisplayed()
    }

    // The period sheet, through the header

    @Test
    fun `tapping the period pill opens the period sheet with its title and five periods`() {
        showHeader()

        periodPill("3 months").performClick()

        shown("Period")
        shown("1 week")
        shown("4 weeks")
        shown("1 year")
        shown("All")
    }

    @Test
    fun `tapping one week in the period sheet asks for one week and closes the sheet`() {
        val asked = mutableListOf<StatsPeriod>()
        showHeader(onPeriod = { asked += it })
        periodPill("3 months").performClick()

        compose.onNodeWithText("1 week").performClick()

        assertEquals(listOf(StatsPeriod.ONE_WEEK), asked)
        notShown("Period")
    }

    // The period sheet on its own

    @Test
    fun `the period sheet has the title and the five periods from the shortest to All`() {
        showSheet()

        shown("Period")
        assertTrue(yOf("1 week") < yOf("4 weeks"))
        assertTrue(yOf("4 weeks") < yOf("3 months"))
        assertTrue(yOf("3 months") < yOf("1 year"))
        assertTrue(yOf("1 year") < yOf("All"))
    }

    @Test
    fun `the chosen period is the selected row`() {
        showSheet(selected = StatsPeriod.ONE_YEAR)

        compose.onNodeWithText("1 year").assertIsSelected()
        compose.onNodeWithText("1 week").assertIsNotSelected()
        compose.onNodeWithText("4 weeks").assertIsNotSelected()
        compose.onNodeWithText("3 months").assertIsNotSelected()
        compose.onNodeWithText("All").assertIsNotSelected()
    }

    @Test
    fun `each period row is at least 56 dp tall`() {
        showSheet()

        compose.onNodeWithText("1 week").assertHeightIsAtLeast(56.dp)
        compose.onNodeWithText("All").assertHeightIsAtLeast(56.dp)
    }

    @Test
    fun `clicking a period row reports that period`() {
        val asked = mutableListOf<StatsPeriod>()
        showSheet(onSelect = { asked += it })

        compose.onNodeWithText("All").performClick()
        compose.onNodeWithText("1 week").performClick()

        assertEquals(listOf(StatsPeriod.ALL, StatsPeriod.ONE_WEEK), asked)
    }

    @Test
    fun `clicking the chosen period row still reports it`() {
        val asked = mutableListOf<StatsPeriod>()
        showSheet(selected = StatsPeriod.THREE_MONTHS, onSelect = { asked += it })

        compose.onNodeWithText("3 months").performClick()

        assertEquals(listOf(StatsPeriod.THREE_MONTHS), asked)
    }
}
