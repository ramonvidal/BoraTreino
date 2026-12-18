package com.boratreino.feature.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.AcwrStatus
import com.boratreino.core.model.StatsReport
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Which new Stats cards each tab shows: when the report has their data, and not when it does not. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h20000dp")
class StatsNewItemsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(report: StatsReport, page: ProgressPage) {
        compose.setContent {
            when (page) {
                ProgressPage.SUMMARY -> SummaryHost(StatsSamples.state(report))
                ProgressPage.MUSCLES -> MusclesHost(StatsSamples.state(report))
                ProgressPage.STRENGTH -> StrengthHost(StatsSamples.state(report))
                ProgressPage.BODY -> BodyHost(StatsSamples.state(report))
            }
        }
    }

    private fun shown(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).onFirst().assertIsDisplayed()

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    private val withStrengthData = StatsSamples.full.copy(
        machineTrends = Phase46Samples.machineTrends,
    )

    private val withHabitData = StatsSamples.full.copy(
        workload = Phase46Samples.workload(AcwrStatus.OPTIMAL),
        patterns = Phase46Samples.patterns(),
        cardioBlocks = Phase46Samples.cardioBlocks,
        cardioInsight = Phase46Samples.cardioInsight,
    )

    @Test
    fun `the Strength tab shows the trends by exercise when the report has them`() {
        show(withStrengthData, ProgressPage.STRENGTH)

        shown("Trends by exercise")
    }

    @Test
    fun `the Strength tab leaves out the trends by exercise when the report has none`() {
        show(StatsSamples.full, ProgressPage.STRENGTH)

        notShown("Trends by exercise")
    }

    @Test
    fun `the Summary tab shows the training load and the patterns when the report has them`() {
        show(withHabitData, ProgressPage.SUMMARY)

        shown("Recent vs usual load")
        shown("When you lift best")
    }

    @Test
    fun `the Summary tab leaves out the training load and the patterns when the report has none`() {
        show(StatsSamples.full, ProgressPage.SUMMARY)

        notShown("Recent vs usual load")
        notShown("When you lift best")
    }

    @Test
    fun `the Summary tab shows the cardio insight when the report has one`() {
        show(withHabitData, ProgressPage.SUMMARY)

        shown("Whole history, 12 sessions")
    }

    @Test
    fun `the Summary tab shows no cardio insight when the report has none`() {
        show(StatsSamples.full.copy(cardioBlocks = Phase46Samples.cardioBlocks), ProgressPage.SUMMARY)

        shown("Cardio")
        notShown("Whole history, 12 sessions")
    }

    @Test
    fun `the Body tab shows the waist to hip ratio when the report has it`() {
        show(StatsSamples.full.copy(waistHip = Phase46Samples.waistHipWeekly), ProgressPage.BODY)

        shown("Waist to hip ratio")
    }

    @Test
    fun `the Body tab leaves out the waist to hip ratio when the report has none`() {
        show(StatsSamples.full, ProgressPage.BODY)

        notShown("Waist to hip ratio")
    }
}
