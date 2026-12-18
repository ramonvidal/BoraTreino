package com.boratreino.feature.progress

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The exercise list of the Strength tab in a few states; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class ProgressScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shoot(name: String, state: ProgressUiState, dark: Boolean = false, fontScale: Float = 1f) {
        compose.setContent { StatsCardHost(dark = dark, fontScale = fontScale) { ExerciseListCard(state = state, onOpen = {}) } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val overview: ProgressUiState = buildProgressState(ProgressSamples.overview, ProgressSamples.today)

    @Test
    fun `progress overview`() = shoot("progress-overview", overview)

    @Test
    fun `progress overview dark`() = shoot("progress-overview-dark", overview, dark = true)

    @Test
    fun `progress overview large text`() = shoot("progress-overview-large", overview, fontScale = 2f)
}
