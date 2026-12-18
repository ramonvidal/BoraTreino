package com.boratreino.feature.progress

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.BodyMeasurement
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
 * The Summary tab: the quick "Your body" card first, then What matters now, Frequency and the Habit tiles; what it
 * says and where its taps go, checked on the text it shows.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h6000dp")
class SummaryContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = OverviewSamples.today

    private fun show(state: StatsUiState, actions: StatsActions = StatsActions()) {
        compose.setContent { SummaryHost(state = state, actions = actions) }
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private fun yOf(text: String): Float = compose.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y

    /** Newest first, as stored: 76.9 kg six days ago, 80 kg twenty days ago (-3.1 kg in the period). */
    private val weights = listOf(WeightEntry(today.minusDays(6), 76.9), WeightEntry(today.minusDays(20), 80.0))

    private fun tape(id: Long, daysAgo: Long, type: MeasurementType, cm: Double) =
        BodyMeasurement(id = id, date = today.minusDays(daysAgo), type = type, valueCm = cm)

    // The quick card

    @Test
    fun `the quick card is the first item of the tab, above What matters now`() {
        show(OverviewSamples.state())

        shown("YOUR BODY")
        assertTrue(yOf("YOUR BODY") < yOf("WHAT MATTERS NOW"))
    }

    @Test
    fun `the quick card shows the latest weight large with its unit`() {
        show(OverviewSamples.state().copy(weights = weights))

        shown("76.9")
        shown("kg")
    }

    @Test
    fun `the quick card says the change in the period and how many days ago the weight was logged`() {
        show(OverviewSamples.state().copy(weights = weights))

        shown("-3.1 kg in the period · last 6 days ago")
    }

    @Test
    fun `a weight logged today says last today`() {
        show(OverviewSamples.state().copy(weights = listOf(WeightEntry(today, 76.9))))

        shown("last today")
    }

    @Test
    fun `a weight logged yesterday says last yesterday`() {
        show(OverviewSamples.state().copy(weights = listOf(WeightEntry(today.minusDays(1), 76.9))))

        shown("last yesterday")
    }

    @Test
    fun `one weight in the period has no change, only how long ago`() {
        show(OverviewSamples.state(findings = emptyList()).copy(weights = listOf(WeightEntry(today.minusDays(6), 76.9))))

        shown("last 6 days ago")
        compose.onNodeWithText("in the period", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the quick card has a small chart of the period's weights`() {
        show(OverviewSamples.state().copy(weights = weights))

        compose.onNodeWithContentDescription("Weight: 80 kg to 76.9 kg").assertIsDisplayed()
    }

    @Test
    fun `with no weight the quick card asks to log it, with no kg and no last line`() {
        show(OverviewSamples.state(findings = emptyList()))

        shown("YOUR BODY")
        shown("Log your weight")
        notShown("kg")
        compose.onNodeWithText("last ", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the quick card has the Weight and Measurement buttons`() {
        show(OverviewSamples.state())

        shown("Weight")
        shown("Measurement")
    }

    @Test
    fun `the quick card is shown even when there is no training data`() {
        show(OverviewSamples.state(report = StatsSamples.empty))

        shown("YOUR BODY")
        shown("Log your weight")
    }

    @Test
    fun `the quick card is shown when the period has no weight but an older weight exists`() {
        show(OverviewSamples.state().copy(weights = listOf(WeightEntry(today.minusDays(200), 70.0))))

        shown("70")
        shown("last 200 days ago")
    }

    // The log sheet from the quick card

    private fun selectedChip(label: String) = compose.onNode(hasText(label) and isSelected())

    @Test
    fun `plus Weight opens the log sheet with Weight selected, at the last weight`() {
        show(OverviewSamples.state().copy(weights = weights))

        compose.onNodeWithText("Weight").performClick()

        shown("Log measurement")
        selectedChip("Weight").assertExists()
        shown("76.9 kg")
    }

    @Test
    fun `plus Measurement opens the sheet on the last tape type logged`() {
        val tapes = listOf(tape(2, 3, MeasurementType.CHEST, 108.0), tape(1, 9, MeasurementType.WAIST, 83.0))
        show(OverviewSamples.state().copy(weights = weights, measurements = tapes))

        compose.onNodeWithText("Measurement").performClick()

        shown("Log measurement")
        selectedChip("Chest").assertExists()
        selectedChip("Weight").assertDoesNotExist()
        shown("108 cm")
    }

    @Test
    fun `plus Measurement opens the sheet on the waist when nothing was measured`() {
        show(OverviewSamples.state(measurements = emptyList()))

        compose.onNodeWithText("Measurement").performClick()

        selectedChip("Waist").assertExists()
        shown("80 cm")
    }

    @Test
    fun `logging an unchanged weight is two taps, the button and Save`() {
        val saved = mutableListOf<Double>()
        show(OverviewSamples.state().copy(weights = weights), StatsActions(onAddWeight = { saved += it }))

        compose.onNodeWithText("Weight").performClick()
        compose.onNodeWithText("Save").performClick()

        compose.waitForIdle()

        assertEquals(listOf(76.9), saved)
        notShown("Log measurement")
    }

    @Test
    fun `logging an unchanged measurement is two taps, and it is saved for today`() {
        val saved = mutableListOf<Triple<LocalDate, MeasurementType, Double>>()
        val tapes = listOf(tape(2, 3, MeasurementType.CHEST, 108.0))
        show(
            OverviewSamples.state().copy(measurements = tapes),
            StatsActions(onAddMeasurement = { date, type, cm -> saved += Triple(date, type, cm) }),
        )

        compose.onNodeWithText("Measurement").performClick()
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf(MeasurementType.CHEST to 108.0), saved.map { it.second to it.third })
        assertEquals(LocalDate.now(), saved.single().first)
    }

    @Test
    fun `the quick card on its own reports the two buttons`() {
        var weight = 0
        var measurement = 0
        compose.setContent {
            StatsCardHost {
                BodyQuickCard(
                    weights = weights,
                    from = today.minusDays(27),
                    today = today,
                    onLogWeight = { weight++ },
                    onLogMeasurement = { measurement++ },
                )
            }
        }

        compose.onNodeWithText("Weight").performClick()
        compose.onNodeWithText("Weight").performClick()
        compose.onNodeWithText("Measurement").performClick()

        assertEquals(2, weight)
        assertEquals(1, measurement)
    }

    // What matters now

    @Test
    fun `the findings are under What matters now, in capitals`() {
        show(OverviewSamples.state())

        shown("WHAT MATTERS NOW")
    }

    @Test
    fun `the low volume finding says the muscle and its sets a week, with the usual`() {
        show(OverviewSamples.state())

        shown("Shoulders: only 4 sets a week")
        shown("The usual is 10 or more.")
    }

    @Test
    fun `the stalled exercise says how long it is stuck and suggests more reps`() {
        show(OverviewSamples.state())

        shown("Lateral raise stuck at 12 kg for 4 trainings")
        shown("Try 14 reps before going up in weight.")
    }

    @Test
    fun `the record names the exercise and weight, and the other records of the week`() {
        show(OverviewSamples.state())

        shown("Record: Calf raise 60 kg")
        shown("${formatWeekdayDate(today.minusDays(1))}. 10 more records in the last 7 days.")
    }

    @Test
    fun `a frequency drop says the new average and the usual one with the goal`() {
        show(OverviewSamples.state(findings = listOf(OverviewSamples.frequencyDrop)))

        shown("Training fell to 1.5 days a week")
        shown("It was 3.5 in the 4 weeks before. Goal: 4.")
    }

    @Test
    fun `a falling exercise says its estimate went down`() {
        show(OverviewSamples.state(findings = listOf(OverviewSamples.stalledFalling)))

        shown("Leg extension down for 3 trainings")
        shown("Estimated 1RM 60 → 54 kg.")
    }

    @Test
    fun `at most three findings are shown`() {
        show(OverviewSamples.state(findings = listOf(OverviewSamples.frequencyDrop) + OverviewSamples.ownerLike))

        shown("Training fell to 1.5 days a week")
        shown("Shoulders: only 4 sets a week")
        shown("Lateral raise stuck at 12 kg for 4 trainings")
        notShown("Record: Calf raise 60 kg")
    }

    @Test
    fun `with no findings the section says nothing needs attention`() {
        show(OverviewSamples.state(findings = emptyList()))

        shown("WHAT MATTERS NOW")
        shown("Nothing needs your attention right now.")
    }

    // Taps on the findings

    @Test
    fun `tapping the low volume finding asks for the sets per muscle group card`() {
        var opened: AnalysisCard? = null
        show(OverviewSamples.state(), StatsActions(onOpenCard = { opened = it }))

        compose.onNodeWithText("Shoulders: only 4 sets a week").performClick()

        assertEquals(AnalysisCard.MUSCLE_SETS, opened)
        assertEquals(ProgressPage.MUSCLES, pageOf(AnalysisCard.MUSCLE_SETS))
    }

    @Test
    fun `tapping the record finding asks for the records card`() {
        var opened: AnalysisCard? = null
        show(OverviewSamples.state(), StatsActions(onOpenCard = { opened = it }))

        compose.onNodeWithText("Record: Calf raise 60 kg").performClick()

        assertEquals(AnalysisCard.RECORDS, opened)
        assertEquals(ProgressPage.STRENGTH, pageOf(AnalysisCard.RECORDS))
    }

    @Test
    fun `tapping the stalled finding opens its exercise`() {
        var opened: Long? = null
        show(OverviewSamples.state(), StatsActions(onOpenMachine = { opened = it }))

        compose.onNodeWithText("Lateral raise stuck at 12 kg for 4 trainings").performClick()

        assertEquals(7L, opened)
    }

    @Test
    fun `tapping a finding that scrolls to the frequency asks for no other tab`() {
        val opened = mutableListOf<AnalysisCard>()
        show(OverviewSamples.state(findings = listOf(OverviewSamples.frequencyDrop)), StatsActions(onOpenCard = { opened += it }))

        compose.onNodeWithText("Training fell to 1.5 days a week").performClick()
        compose.waitForIdle()

        assertEquals(emptyList<AnalysisCard>(), opened)
        shown("Frequency")
    }

    // Frequency

    @Test
    fun `the frequency section shows the week, its goal, the streak and the goal`() {
        show(OverviewSamples.state())

        shown("Frequency")
        shown("of 4 trainings")
        shown("this week")
        shown("2 weeks in a row on goal")
        shown("goal: 4 a week")
    }

    @Test
    fun `the frequency bars are described day by day with their day and month`() {
        show(OverviewSamples.state())

        compose.onNodeWithContentDescription(
            "Training days in the last 4 weeks: 12/10: 3, 19/10: 4, 26/10: 1, 1/11: 2",
        ).assertIsDisplayed()
    }

    @Test
    fun `the Calendar link opens the calendar`() {
        var calendar = false
        show(OverviewSamples.state(), StatsActions(onOpenCalendar = { calendar = true }))

        compose.onNodeWithText("Calendar").performClick()

        assertEquals(true, calendar)
    }

    @Test
    fun `without a frequency summary the section is left out`() {
        show(OverviewSamples.state(frequency = null))

        notShown("Frequency")
    }

    // Habit

    @Test
    fun `the habit section shows the cardio, the session length and the time between sets since its start`() {
        show(OverviewSamples.state())

        shown("Habit")
        shown("since 6 Oct")
        shown("3 × cardio")
        shown("60 min a training")
        shown("3 min between sets")
    }

    @Test
    fun `without habit data the habit section is left out`() {
        show(OverviewSamples.state(habit = null))

        notShown("Habit")
    }

    // What moved to other tabs

    @Test
    fun `the strength section, the body tile and the analysis row are not on the Summary any more`() {
        show(OverviewSamples.state())

        notShown("Estimated 1RM, 4 weeks")
        notShown("GOING UP")
        notShown("Detailed analysis")
        notShown("Sets per muscle group")
        compose.onAllNodesWithText("Log your waist, hips and more to follow your body.").assertCountEquals(0)
    }

    // Empty periods and the blank page

    @Test
    fun `an empty period shows the quick card, the empty card and Frequency only`() {
        show(OverviewSamples.state(report = StatsSamples.empty, findings = OverviewSamples.ownerLike))

        shown("YOUR BODY")
        shown("No training in this period yet")
        shown("Frequency")
        notShown("WHAT MATTERS NOW")
        notShown("Habit")
    }

    @Test
    fun `the empty card comes after the quick card`() {
        show(OverviewSamples.state(report = StatsSamples.empty))

        assertTrue(yOf("YOUR BODY") < yOf("No training in this period yet"))
    }

    @Test
    fun `before the first report the Summary draws nothing`() {
        show(StatsUiState())

        notShown("YOUR BODY")
        notShown("WHAT MATTERS NOW")
    }
}
