package com.boratreino.feature.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Finding
import com.boratreino.core.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The performance drop finding on the Summary tab: what it says, and that a tap asks for the trend card (Strength tab). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h6000dp")
class PerformanceDropCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val drop = Finding.PerformanceDrop(
        machines = listOf(
            ProgressSamples.machine(1, "Leg press", MuscleGroup.LEGS),
            ProgressSamples.machine(3, "Lat pulldown", MuscleGroup.BACK),
            ProgressSamples.machine(5, "Biceps curl", MuscleGroup.ARMS),
        ),
    )

    private fun show(actions: StatsActions = StatsActions()) {
        compose.setContent { SummaryHost(state = OverviewSamples.state(findings = listOf(drop)), actions = actions) }
    }

    @Test
    fun `the finding says the performance dropped this week`() {
        show()

        compose.onNodeWithText("Performance dropped this week").assertIsDisplayed()
    }

    @Test
    fun `the finding names the exercises it is lower in`() {
        show()

        compose.onNodeWithText(
            "Lower in 3 exercises: Leg press, Lat pulldown, Biceps curl. Sleep, food or too much failure? A lighter week can help.",
        ).assertIsDisplayed()
    }

    @Test
    fun `tapping the finding asks for the trend card, which is on the Strength tab`() {
        var opened: AnalysisCard? = null
        show(StatsActions(onOpenCard = { opened = it }))

        compose.onNodeWithText("Performance dropped this week").performClick()

        assertEquals(AnalysisCard.TREND, opened)
        assertEquals(ProgressPage.STRENGTH, pageOf(AnalysisCard.TREND))
    }
}
