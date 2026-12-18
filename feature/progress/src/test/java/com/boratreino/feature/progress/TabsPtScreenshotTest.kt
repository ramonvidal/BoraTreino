package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.StatsPeriod
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The four tabs of the Progress tab in Portuguese: light, dark and large text, and an empty period; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w360dp-h3000dp")
class TabsPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val body = BodyTabSamples.state()

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent { content() }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-pt.png")
    }

    private val noTraining = BodyTabSamples.state().copy(report = StatsSamples.empty)

    // Summary

    @Test
    fun `summary tab`() = shoot("tab-summary") { SummaryHost(body) }

    @Test
    fun `summary tab dark`() = shoot("tab-summary-dark") { SummaryHost(body, dark = true) }

    @Test
    fun `summary tab large text`() = shoot("tab-summary-large") { SummaryHost(body, fontScale = 1.5f) }

    @Test
    fun `summary tab with header`() = shoot("tab-summary-header") {
        Column(Modifier.fillMaxSize()) {
            ProgressHeader(
                page = ProgressPage.SUMMARY,
                onPage = {},
                period = StatsPeriod.FOUR_WEEKS,
                onPeriod = {},
                modifier = Modifier.fillMaxWidth(),
            )
            SummaryHost(body)
        }
    }

    @Test
    fun `summary tab without weight`() = shoot("tab-summary-no-weight") {
        SummaryHost(BodyTabSamples.state(weights = emptyList(), measurements = emptyList()))
    }

    @Test
    fun `summary tab empty period`() = shoot("tab-summary-empty") { SummaryHost(noTraining) }

    // Muscles

    @Test
    fun `muscles tab`() = shoot("tab-muscles") { MusclesHost(body) }

    @Test
    fun `muscles tab dark`() = shoot("tab-muscles-dark") { MusclesHost(body, dark = true) }

    @Test
    fun `muscles tab empty period`() = shoot("tab-muscles-empty") { MusclesHost(noTraining) }

    // Strength

    @Test
    fun `strength tab`() = shoot("tab-strength") { StrengthHost(body) }

    @Test
    fun `strength tab dark`() = shoot("tab-strength-dark") { StrengthHost(body, dark = true) }

    @Test
    fun `strength tab empty period`() = shoot("tab-strength-empty") { StrengthHost(noTraining) }

    // Body

    @Test
    fun `body tab`() = shoot("tab-body") { BodyHost(body) }

    @Test
    fun `body tab dark`() = shoot("tab-body-dark") { BodyHost(body, dark = true) }

    @Test
    fun `body tab large text`() = shoot("tab-body-large") { BodyHost(body, fontScale = 1.5f) }

    @Test
    fun `body tab without weight or measures`() = shoot("tab-body-empty") {
        BodyHost(BodyTabSamples.state(weights = emptyList(), measurements = emptyList()))
    }
}
