package com.boratreino.feature.progress

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.Sex
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The Body composition card: the estimate when the tape measurements are there, what is missing when they are not, and
 * the protein target with the line that says where it comes from. Male 180 cm, 80 kg unless a test says otherwise.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w500dp-h6000dp")
class BodyCompositionCardTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = StatsSamples.today
    private val male = BodyProfile(sex = Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0)

    private fun measure(id: Long, type: MeasurementType, cm: Double) =
        BodyMeasurement(id = id, date = today.minusDays(2), type = type, valueCm = cm)

    private fun show(
        profile: BodyProfile? = male,
        measurements: List<BodyMeasurement> = emptyList(),
    ) {
        val state = StatsSamples.state().copy(profile = profile, measurements = measurements, bodyWeightKg = 80.0)
        compose.setContent { StatsCardHost { BodyCompositionCard(state, today) } }
    }

    private fun shown(text: String) = compose.onNodeWithText(text).assertIsDisplayed()

    private fun notShown(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    // With the tape measurements

    @Test
    fun `with waist and neck the card shows the body fat and the lean and fat mass`() {
        show(measurements = listOf(measure(1, MeasurementType.WAIST, 90.0), measure(2, MeasurementType.NECK, 40.0)))

        shown("Body composition")
        shown("18.5% body fat")
        shown("Lean mass 65.23 kg, fat 14.77 kg")
    }

    @Test
    fun `with the composition the protein target is for the lean mass`() {
        show(measurements = listOf(measure(1, MeasurementType.WAIST, 90.0), measure(2, MeasurementType.NECK, 40.0)))

        shown("Protein: about 130 g a day (105–155 g)")
        shown("From lean mass.")
        notShown("From body weight.")
    }

    @Test
    fun `with the composition there is nothing missing to say`() {
        show(measurements = listOf(measure(1, MeasurementType.WAIST, 90.0), measure(2, MeasurementType.NECK, 40.0)))

        notShown("To estimate body fat, log: Neck.")
    }

    @Test
    fun `with the composition the card shows the US Navy note`() {
        show(measurements = listOf(measure(1, MeasurementType.WAIST, 90.0), measure(2, MeasurementType.NECK, 40.0)))

        shown("Estimate from tape measurements (US Navy formula); not a medical result.")
    }

    // Without the tape measurements

    @Test
    fun `with the waist but no neck the card says the neck is missing`() {
        show(measurements = listOf(measure(1, MeasurementType.WAIST, 90.0)))

        shown("To estimate body fat, log: Neck.")
        notShown("18.5% body fat")
    }

    @Test
    fun `a woman with no tape measurements is asked for waist, neck and hips`() {
        show(profile = male.copy(sex = Sex.FEMALE), measurements = emptyList())

        shown("To estimate body fat, log: Waist, Neck, Hips.")
    }

    @Test
    fun `a man is not asked for hips`() {
        show(measurements = emptyList())

        shown("To estimate body fat, log: Waist, Neck.")
        notShown("To estimate body fat, log: Waist, Neck, Hips.")
    }

    @Test
    fun `without the composition the US Navy note is not shown`() {
        show(measurements = listOf(measure(1, MeasurementType.WAIST, 90.0)))

        notShown("Estimate from tape measurements (US Navy formula); not a medical result.")
    }

    @Test
    fun `without the composition the protein target is for the body weight and says so once`() {
        show(measurements = listOf(measure(1, MeasurementType.WAIST, 90.0)))

        shown("Protein: about 130 g a day (95–160 g)")
        shown("From body weight.")
        notShown("From lean mass.")
    }

    // Without a profile

    @Test
    fun `without a profile the card asks for height and weight in Settings and gives no protein target`() {
        show(profile = null)

        shown("Add your height and weight in Settings to estimate body fat.")
        notShown("From body weight.")
        notShown("From lean mass.")
        notShown("Estimate from tape measurements (US Navy formula); not a medical result.")
    }
}
