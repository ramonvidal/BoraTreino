package com.boratreino.feature.progress

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.StatsReport
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The "Sets per muscle group" card in Baianês: thirteen weeks, one week, a group opened, dark and large text. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h1600dp")
class MuscleSetsCardPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val full = StatsSamples.full

    private fun show(report: StatsReport = full, dark: Boolean = false, fontScale: Float = 1f, expandable: Boolean = true) {
        compose.setContent {
            StatsCardHost(dark, fontScale) { MuscleSetsCard(report, StatsSamples.machineNames, expandable = expandable) }
        }
    }

    private fun shoot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")

    @Test
    fun `thirteen weeks`() {
        show()
        shoot("muscle-sets-thirteen-weeks-pt")
    }

    @Test
    fun `one week`() {
        show(report = StatsSamples.oneWeek)
        shoot("muscle-sets-one-week-pt")
    }

    @Test
    fun `a group opened`() {
        show()
        compose.onNodeWithText("10 séries").performClick()
        shoot("muscle-sets-opened-pt")
    }

    @Test
    fun `overview version without the expand hint`() {
        show(expandable = false)
        shoot("muscle-sets-overview-pt")
    }

    @Test
    fun `dark`() {
        show(dark = true)
        shoot("muscle-sets-dark-pt")
    }

    @Test
    fun `large text`() {
        show(fontScale = 2f)
        shoot("muscle-sets-large-pt")
    }
}
