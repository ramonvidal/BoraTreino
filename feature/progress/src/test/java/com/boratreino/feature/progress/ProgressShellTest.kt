package com.boratreino.feature.progress

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.WeightEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Progress tab: one header over four tabs, the period on every tab, a tap on a tab switches the content. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h6000dp")
class ProgressShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Shows the tab over view models on the full sample, and waits until the Summary has its report. */
    private fun show(weights: List<WeightEntry> = emptyList(), onOpenMachine: (Long) -> Unit = {}) {
        val stats = statsViewModel(weights = weights)
        val exercises = progressViewModel()
        compose.setContent {
            StatsScreenHost {
                ProgressShell(
                    onOpenMachine = onOpenMachine,
                    onOpenCalendar = {},
                    statsViewModel = stats,
                    progressViewModel = exercises,
                )
            }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("YOUR BODY").fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** A tab of the header. Its label is also the content description, which no other node shares. */
    private fun tab(label: String) = compose.onNodeWithContentDescription(label)

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    @Test
    fun `the Summary is the first tab`() {
        show()

        tab("Summary").assertIsSelected()
        shown("YOUR BODY")
        notShown("Sets per muscle group")
    }

    @Test
    fun `the header has the four tabs and the period pill`() {
        show()

        listOf("Summary", "Muscles", "Strength", "Body").forEach { tab(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("Period: ", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the period pill is on every tab`() {
        show()

        listOf("Summary", "Muscles", "Strength", "Body").forEach { label ->
            tab(label).performClick()
            compose.waitForIdle()

            compose.onNodeWithContentDescription("Period: ", substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun `tapping Muscles shows the muscle cards and hides the Summary`() {
        show()

        tab("Muscles").performClick()

        tab("Muscles").assertIsSelected()
        shown("Sets per muscle group")
        notShown("YOUR BODY")
    }

    @Test
    fun `tapping Strength shows the records and the exercise list`() {
        show()

        tab("Strength").performClick()

        tab("Strength").assertIsSelected()
        shown("Records")
        shown("Exercises")
        notShown("YOUR BODY")
    }

    @Test
    fun `tapping Body shows the weight card and the measurement tiles`() {
        show()

        tab("Body").performClick()

        tab("Body").assertIsSelected()
        shown("Log weight")
        shown("MEASUREMENTS")
        notShown("YOUR BODY")
    }

    @Test
    fun `tapping Summary again brings the Summary back`() {
        show()
        tab("Body").performClick()

        tab("Summary").performClick()

        shown("YOUR BODY")
        notShown("Log weight")
    }

    @Test
    fun `an exercise in the Strength tab opens that machine`() {
        var opened: Long? = null
        show(onOpenMachine = { opened = it })
        tab("Strength").performClick()

        compose.onNodeWithText("Chest press").performClick()

        assertEquals(6L, opened)
    }

    @Test
    fun `a record finding on the Summary moves to the Strength tab`() {
        show()

        compose.onNodeWithText("Record: Leg press 100 kg").performClick()
        compose.waitForIdle()

        tab("Strength").assertIsSelected()
        shown("Records")
        notShown("YOUR BODY")
    }

    @Test
    fun `the quick card shows the last weight and how long ago it was logged`() {
        val today = statsTestClock.instant().atZone(statsTestClock.zone).toLocalDate()
        show(weights = listOf(WeightEntry(today.minusDays(6), 76.9), WeightEntry(today.minusDays(20), 80.0)))

        shown("76.9")
        shown("-3.1 kg in the period · last 6 days ago")
    }
}
