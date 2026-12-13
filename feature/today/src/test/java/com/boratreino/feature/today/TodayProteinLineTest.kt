package com.boratreino.feature.today

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.DayKind
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The energy line on Today: the protein target is on it next to the kcal, and it goes when the estimate does. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class TodayProteinLineTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(energy: DayEnergyUi?) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    TodayContent(
                        state = TodaySamples.routineBNotStarted.copy(energy = energy),
                        actions = TodayActions(),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    private fun protein(): Boolean = compose.onAllNodesWithText("Protein", substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `the energy line shows the protein target next to the kcal`() {
        show(DayEnergyUi(2340, DayKind.TRAINING_EXPECTED, proteinGrams = 130))

        compose.onNodeWithText("About 2,340 kcal today · Protein: about 130 g").assertIsDisplayed()
    }

    @Test
    fun `a rest day shows the protein target too`() {
        show(DayEnergyUi(2150, DayKind.REST, proteinGrams = 130))

        compose.onNodeWithText("Rest day: about 2,150 kcal · Protein: about 130 g").assertIsDisplayed()
    }

    @Test
    fun `without a protein target the energy line shows the kcal only`() {
        show(DayEnergyUi(2340, DayKind.TRAINING_EXPECTED, proteinGrams = null))

        compose.onNodeWithText("About 2,340 kcal today").assertIsDisplayed()
        assertTrue("protein shown without a target", !protein())
    }

    @Test
    fun `with the estimate hidden there is no energy line and no protein target`() {
        show(null)

        compose.onAllNodesWithText("kcal", substring = true).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        assertTrue("protein shown while hidden", !protein())
    }
}
