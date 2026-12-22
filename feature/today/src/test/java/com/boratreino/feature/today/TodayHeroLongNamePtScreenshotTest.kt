package com.boratreino.feature.today

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Today hero with a long routine name in Baianês, so the switcher and "Concluir treino" can be checked by eye; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h1600dp")
class TodayHeroLongNamePtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the hero with a long routine name in pt`() {
        compose.setHeroWithName(LONG_NAME_PT)

        compose.onRoot().captureRoboImage("build/outputs/roborazzi/today-hero-long-name-pt.png")
    }
}
