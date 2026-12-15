package com.boratreino.feature.progress

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.StatsPeriod
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The Stats page and each of its cards in Baianês; saved to build/outputs/roborazzi. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w411dp-h3000dp")
class StatsPtScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val full = StatsSamples.full

    private fun page(name: String, state: StatsUiState, dark: Boolean = false, fontScale: Float = 1f) {
        compose.setContent { AnalysisHost(state, dark = dark, fontScale = fontScale) }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-pt.png")
    }

    private fun card(name: String, dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent { StatsCardHost(dark, fontScale) { content() } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name-pt.png")
    }

    // The page

    @Test
    fun `stats full`() = page("stats-full", StatsSamples.state())

    @Test
    fun `stats full dark`() = page("stats-full-dark", StatsSamples.state(), dark = true)

    @Test
    fun `stats full large text`() = page("stats-full-large", StatsSamples.state(), fontScale = 2f)

    @Test
    fun `stats empty period`() = page("stats-empty", StatsSamples.state(StatsSamples.empty))

    @Test
    fun `stats empty period dark`() = page("stats-empty-dark", StatsSamples.state(StatsSamples.empty), dark = true)

    @Test
    fun `stats cardio only`() = page("stats-cardio-only", StatsSamples.state(StatsSamples.cardioOnly))

    @Test
    fun `stats not loaded`() = page("stats-loading", StatsUiState())

    @Test
    fun `stats one year selected`() =
        page("stats-one-year", StatsSamples.state(full.copy(period = StatsPeriod.ONE_YEAR)))

    // The cards, light

    @Test
    fun `weekly volume card`() = card("stats-weekly-volume") { WeeklyVolumeCard(full) }

    @Test
    fun `muscle sets card`() = card("stats-muscle-sets") { MuscleSetsCard(full, StatsSamples.machineNames, expandable = true) }

    @Test
    fun `recency card`() = card("stats-recency") { RecencyCard(full) }

    @Test
    fun `records card`() = card("stats-records") { RecordsCard(full, {}) }

    @Test
    fun `rep ranges card`() = card("stats-rep-ranges") { RepRangesCard(full) }

    @Test
    fun `empty card`() = card("stats-empty-card") { StatsEmptyCard() }

    // The cards, dark

    @Test
    fun `weekly volume card dark`() = card("stats-weekly-volume-dark", dark = true) { WeeklyVolumeCard(full) }

    @Test
    fun `muscle sets card dark`() = card("stats-muscle-sets-dark", dark = true) { MuscleSetsCard(full, StatsSamples.machineNames, expandable = true) }

    @Test
    fun `recency card dark`() = card("stats-recency-dark", dark = true) { RecencyCard(full) }

    @Test
    fun `rep ranges card dark`() = card("stats-rep-ranges-dark", dark = true) { RepRangesCard(full) }

    // The cards, largest font

    @Test
    fun `muscle sets card large text`() =
        card("stats-muscle-sets-large", fontScale = 2f) { MuscleSetsCard(full, StatsSamples.machineNames, expandable = true) }

    @Test
    fun `records card large text`() = card("stats-records-large", fontScale = 2f) { RecordsCard(full, {}) }

    @Test
    fun `recency card large text`() = card("stats-recency-large", fontScale = 2f) { RecencyCard(full) }
}
