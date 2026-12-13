package com.boratreino.feature.calendar

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.DayKind
import com.boratreino.core.ui.theme.BoraTreinoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The two training lines above the selected day's energy line, in English. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h2400dp")
class CalendarTrainingBurnTest {
    @get:Rule
    val compose = createComposeRule()

    private val burnLine = "Training: about %d kcal (about %d more than at rest)"
    private val splitLine = "Strength %d · Cardio %d kcal"

    private fun show(state: CalendarUiState) {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    CalendarContent(state = state, actions = CalendarActions(), modifier = Modifier.fillMaxSize())
                }
            }
        }
    }

    private fun dayWith(training: TrainingBurnUi?) =
        CalendarSamples.monthWithTraining.copy(energy = DayEnergyUi(2340, DayKind.TRAINED), training = training)

    @Test
    fun `the burn line shows the gross and the net over rest`() {
        show(dayWith(TrainingBurnUi(gross = 420, net = 330, strength = 320, cardio = 100)))

        compose.onNodeWithText(burnLine.format(420, 330)).assertExists()
    }

    @Test
    fun `the split line is shown when there is strength and cardio`() {
        show(dayWith(TrainingBurnUi(gross = 420, net = 330, strength = 320, cardio = 100)))

        compose.onNodeWithText(splitLine.format(320, 100)).assertExists()
    }

    @Test
    fun `the split line is hidden with strength only`() {
        show(dayWith(TrainingBurnUi(gross = 320, net = 240, strength = 320, cardio = 0)))

        compose.onNodeWithText(burnLine.format(320, 240)).assertExists()
        compose.onNodeWithText(splitLine.format(320, 0)).assertDoesNotExist()
    }

    @Test
    fun `the split line is hidden with cardio only`() {
        show(dayWith(TrainingBurnUi(gross = 100, net = 90, strength = 0, cardio = 100)))

        compose.onNodeWithText(burnLine.format(100, 90)).assertExists()
        compose.onNodeWithText(splitLine.format(0, 100)).assertDoesNotExist()
    }

    @Test
    fun `no training lines without a training burn`() {
        show(dayWith(null))

        compose.onAllNodesWithText("Training: about", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Strength", substring = true).assertCountEquals(0)
    }
}
