package com.boratreino.feature.progress

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The exercise list of the Strength tab, in Baianês, to check the translated text fits; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h1600dp")
class ProgressPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `progress overview pt`() {
        val overview = buildProgressState(ProgressSamples.overview, ProgressSamples.today)
        compose.setContent { StatsCardHost { ExerciseListCard(state = overview, onOpen = {}) } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/progress-overview-pt.png")
    }
}
