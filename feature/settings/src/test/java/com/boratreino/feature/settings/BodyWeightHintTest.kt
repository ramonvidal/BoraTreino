package com.boratreino.feature.settings

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The "Your body" card no longer logs weights: it only points to Progress (English). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h2000dp")
class BodyWeightHintTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(body: BodyCardState) {
        compose.setContent {
            BoraTreinoTheme {
                Surface { BodySection(body, SettingsActions()) }
            }
        }
    }

    @Test
    fun `the weight row points to Measurements in Progress`() {
        show(SettingsBodySamples.filled)

        compose.onNodeWithText("Log your weight over time in Progress \u203A Measurements.").assertIsDisplayed()
    }

    @Test
    fun `there is no log weight row or recent weights list`() {
        show(SettingsBodySamples.filled)

        assertEquals(0, compose.onAllNodesWithText("Log today's weight").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Recent weights").fetchSemanticsNodes().size)
    }

    @Test
    fun `the weight row shows the profile weight`() {
        show(SettingsBodySamples.filled)

        compose.onNodeWithText("Weight (kg)").assertIsDisplayed()
        compose.onNodeWithText("80").assertIsDisplayed()
    }
}
