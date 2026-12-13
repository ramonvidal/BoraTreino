package com.boratreino.feature.progress

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.Sex
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Body section of Analysis with the body composition card (waist and neck measured), English and Baianês. */
private fun bodyState(): StatsUiState {
    val today = StatsSamples.today
    return StatsSamples.state().copy(
        profile = BodyProfile(sex = Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0),
        bodyWeightKg = 80.0,
        measurements = listOf(
            BodyMeasurement(id = 1, date = today.minusDays(2), type = MeasurementType.WAIST, valueCm = 90.0),
            BodyMeasurement(id = 2, date = today.minusDays(2), type = MeasurementType.NECK, valueCm = 40.0),
        ),
    )
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h12000dp")
class BodyCompositionScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `analysis body section with body composition`() {
        compose.setContent { AnalysisHost(bodyState(), section = AnalysisSection.BODY) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/analysis-body-composition.png")
    }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h12000dp")
class BodyCompositionPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `analysis body section with body composition pt`() {
        compose.setContent { AnalysisHost(bodyState(), section = AnalysisSection.BODY) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/analysis-body-composition-pt.png")
    }
}
