package com.boratreino.feature.progress

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The "Sets per muscle group" card in English: this week, the last four weeks, a group opened, dark and large text. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-w411dp-h1600dp")
class MuscleSetsCardScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val full = StatsSamples.full

    private fun show(dark: Boolean = false, fontScale: Float = 1f, expandable: Boolean = true) {
        compose.setContent {
            StatsCardHost(dark, fontScale) { MuscleSetsCard(full, StatsSamples.machineNames, expandable = expandable) }
        }
    }

    private fun shoot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")

    @Test
    fun `this week`() {
        show()
        shoot("muscle-sets-this-week")
    }

    @Test
    fun `four weeks`() {
        show()
        compose.onNodeWithText("4 weeks").performClick()
        shoot("muscle-sets-four-weeks")
    }

    @Test
    fun `a group opened`() {
        show()
        compose.onNodeWithText("10 sets").performClick()
        shoot("muscle-sets-opened")
    }

    @Test
    fun `overview version without the expand hint`() {
        show(expandable = false)
        shoot("muscle-sets-overview")
    }

    @Test
    fun `dark`() {
        show(dark = true)
        shoot("muscle-sets-dark")
    }

    @Test
    fun `large text`() {
        show(fontScale = 2f)
        shoot("muscle-sets-large")
    }
}
