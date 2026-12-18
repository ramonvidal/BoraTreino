package com.boratreino.feature.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.ProgressMetric
import com.boratreino.core.model.StrengthSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Strength tab: records, who is rising or stalled, the exercise list (six rows, then "See all"), trends, rep
 * ranges and the collapsed "Estimates" row.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h20000dp")
class StrengthContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = StatsSamples.today

    /** Eight exercises: Leg press, Lat pulldown, Chest press, Pull-ups and "Extra 5" to "Extra 8". */
    private val exercises = ProgressUiState(
        loaded = true,
        today = today,
        machines = listOf(
            row(ProgressSamples.legPress),
            row(ProgressSamples.latPulldown),
            row(ProgressSamples.chestPress),
            row(ProgressSamples.pullUps),
        ) + (5..8).map { row(ProgressSamples.machine(100L + it, "Extra $it", MuscleGroup.BACK)) },
    )

    private fun row(machine: Machine) = MachineRow(
        machine = machine,
        metric = ProgressMetric.WEIGHT,
        best = 100.0,
        lastTrained = today,
        trend = listOf(90.0, 100.0),
    )

    /** The owner's case with strength data, 80 kg of body weight and a strength index for the two estimate cards. */
    private val estimatesState = BodyInsightSamples.state(
        StatsSamples.full.copy(
            strengthNow = BodyInsightSamples.strengthNow,
            strengthIndex = BodyInsightSamples.strengthIndex,
        ),
        bodyWeightKg = 80.0,
        weights = BodyInsightSamples.weights,
    )

    private fun show(
        state: StatsUiState = OverviewSamples.state(),
        actions: StatsActions = StatsActions(),
        progress: ProgressUiState = ProgressUiState(),
    ) {
        compose.setContent { StrengthHost(state = state, actions = actions, progress = progress) }
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private fun yOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    // The order of the tab

    @Test
    fun `the cards are in the order of the spec`() {
        show(
            OverviewSamples.state(report = OverviewSamples.report.copy(machineTrends = Phase46Samples.machineTrends)),
            progress = exercises,
        )

        assertTrue(yOf("Records") < yOf("GOING UP"))
        assertTrue(yOf("GOING UP") < yOf("Exercises"))
        assertTrue(yOf("Exercises") < yOf("Trends by exercise"))
        assertTrue(yOf("Trends by exercise") < yOf("Rep ranges"))
        assertTrue(yOf("Rep ranges") < yOf("Estimates"))
    }

    @Test
    fun `the tab has none of the cards of the other tabs`() {
        show(progress = exercises)

        notShown("Sets per muscle group")
        notShown("Weekly volume")
        notShown("YOUR BODY")
        notShown("WHAT MATTERS NOW")
        notShown("Log weight")
    }

    // Records and the rest of the old Analysis strength section

    @Test
    fun `the records show what was beaten and when`() {
        show(StatsSamples.state())

        shown("Heaviest: 100 kg")
        shown("Most reps: 12 at 40 kg")
        assertTrue(compose.onAllNodesWithText("30 Oct").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `the rep ranges show their percentages`() {
        show(StatsSamples.state())

        compose.onNodeWithContentDescription(
            "1 to 5 reps: 10 %. 6 to 8 reps: 30 %. 9 to 12 reps: 45 %. 13 or more reps: 15 %",
        ).assertIsDisplayed()
        shown("Rep ranges")
    }

    @Test
    fun `a tap on a record opens its exercise`() {
        var opened: Long? = null
        show(StatsSamples.state(), StatsActions(onOpenMachine = { opened = it }))

        compose.onNodeWithText("Shoulder press").performClick()

        assertEquals(4L, opened)
    }

    @Test
    fun `the trends by exercise are on this tab when the report has them`() {
        show(StatsSamples.state(StatsSamples.fullWithTrends))

        shown("Trends by exercise")
    }

    @Test
    fun `the strength section has its period and its three groups`() {
        show()

        shown("Strength")
        shown("Estimated 1RM, 4 weeks")
        shown("GOING UP")
        shown("FLAT OR GOING DOWN")
        shown("CHECK THIS VALUE")
    }

    @Test
    fun `without anything to compare the strength section says so`() {
        show(OverviewSamples.state(strength = StrengthSummary.EMPTY))

        shown("Train an exercise in two different weeks of the period to compare.")
    }

    @Test
    fun `the strength section rows show their numbers`() {
        show()

        shown("95 → 100 kg")
        shown("+5%")
        shown("70 kg × 10 · 2 trainings")
        shown("0%")
    }

    @Test
    fun `a flagged jump is under Check this value and is never a riser`() {
        show()

        shown("Check this value")
        shown("20 → 35 kg in 3 days")
        assertEquals(1, compose.onAllNodesWithText("Biceps curl").fetchSemanticsNodes().size)
    }

    @Test
    fun `a tap on a flagged jump opens its exercise`() {
        var opened: Long? = null
        show(actions = StatsActions(onOpenMachine = { opened = it }))

        compose.onNodeWithText("Biceps curl").performClick()

        assertEquals(5L, opened)
    }

    @Test
    fun `one week keeps the records and rep ranges and has no strength vs weight chart`() {
        show(StatsSamples.state(StatsSamples.oneWeek).copy(bodyWeightKg = 80.0))

        shown("Records")
        shown("Rep ranges")
        notShown("Body weight and strength together")
    }

    // The exercise list

    @Test
    fun `the exercise list is on the tab, six rows then See all`() {
        show(progress = exercises)

        shown("Exercises")
        shown("Extra 6")
        notShown("Extra 7")
        shown("See all 8 exercises")
    }

    @Test
    fun `See all expands the list in place`() {
        show(progress = exercises)

        compose.onNodeWithText("See all 8 exercises").performClick()

        shown("Extra 7")
        shown("Extra 8")
        notShown("See all 8 exercises")
    }

    @Test
    fun `a tap on an exercise opens that machine`() {
        var opened: Long? = null
        show(actions = StatsActions(onOpenMachine = { opened = it }), progress = exercises)

        compose.onNodeWithText("Chest press").performClick()

        assertEquals(ProgressSamples.chestPress.id, opened)
    }

    @Test
    fun `without exercises there is no exercise list`() {
        show(progress = ProgressUiState(loaded = true))

        notShown("Exercises")
    }

    @Test
    fun `an empty period shows the friendly card and still lists the exercises`() {
        show(StatsSamples.state(StatsSamples.empty), progress = exercises)

        shown("No training in this period yet")
        shown("Exercises")
        notShown("Records")
        notShown("Estimates")
    }

    // Estimates

    @Test
    fun `the estimates row is collapsed by default, with what is inside`() {
        show(estimatesState)

        shown("Estimates")
        shown("Strength per body weight · strength and body weight")
        notShown("Strength per body weight")
        notShown("Body weight and strength together")
    }

    @Test
    fun `tapping Estimates shows both estimate cards`() {
        show(estimatesState)

        compose.onNodeWithText("Estimates").performClick()

        shown("Strength per body weight")
        shown("Body weight and strength together")
    }

    @Test
    fun `tapping Estimates again hides the cards`() {
        show(estimatesState)
        compose.onNodeWithText("Estimates").performClick()

        compose.onNodeWithText("Estimates").performClick()

        notShown("Strength per body weight")
        notShown("Body weight and strength together")
    }

    @Test
    fun `the estimate cards come after the rep ranges`() {
        show(estimatesState)
        compose.onNodeWithText("Estimates").performClick()

        assertTrue(yOf("Rep ranges") < yOf("Estimates"))
        assertTrue(yOf("Estimates") < yOf("Strength per body weight"))
    }

    @Test
    fun `one week has strength per body weight inside the estimates, not the strength vs weight chart`() {
        show(StatsSamples.state(StatsSamples.oneWeek).copy(bodyWeightKg = 80.0))
        compose.onNodeWithText("Estimates").performClick()

        shown("Strength per body weight")
        notShown("Body weight and strength together")
    }

    @Test
    fun `the estimates row is left out when no estimate card has data`() {
        show(StatsSamples.state(StatsSamples.full.copy(strengthNow = emptyList())).copy(bodyWeightKg = 80.0))

        notShown("Estimates")
    }

    @Test
    fun `before the first report the tab is blank`() {
        show(StatsUiState(), progress = exercises)

        notShown("Records")
        notShown("Estimates")
        notShown("Exercises")
    }
}
