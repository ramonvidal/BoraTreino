package com.boratreino.feature.calendar

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.DayKind
import com.boratreino.core.ui.theme.BoraTreinoTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** A day detail with the training lines above the energy line, in Baianês; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h2400dp")
class CalendarTrainingPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val withBoth = CalendarSamples.monthWithTraining.copy(
        energy = DayEnergyUi(2340, DayKind.TRAINED),
        training = TrainingBurnUi(gross = 420, net = 330, strength = 320, cardio = 100),
    )

    @Test
    fun `day detail with training lines in pt`() {
        compose.setContent {
            BoraTreinoTheme {
                Surface(Modifier.fillMaxSize()) {
                    CalendarContent(state = withBoth, actions = CalendarActions(), modifier = Modifier.fillMaxSize())
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/calendar-training-pt.png")
    }
}
