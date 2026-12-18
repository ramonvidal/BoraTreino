package com.boratreino.feature.progress

import com.boratreino.core.model.Finding
import com.boratreino.core.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Test

/** What a tap on each kind of finding opens. */
class FindingTargetTest {
    @Test
    fun `a frequency drop scrolls the Summary tab to the frequency section`() {
        assertEquals(FindingTarget.Frequency, findingTarget(OverviewSamples.frequencyDrop))
    }

    @Test
    fun `a low volume finding opens the sets per muscle group card, on the Muscles tab`() {
        assertEquals(FindingTarget.Analysis(AnalysisCard.MUSCLE_SETS), findingTarget(OverviewSamples.lowVolume))
        assertEquals(ProgressPage.MUSCLES, pageOf(AnalysisCard.MUSCLE_SETS))
    }

    @Test
    fun `a stalled exercise opens that exercise`() {
        assertEquals(FindingTarget.Machine(7L), findingTarget(OverviewSamples.stalledFlat))
    }

    @Test
    fun `a falling exercise opens that exercise too`() {
        assertEquals(FindingTarget.Machine(9L), findingTarget(OverviewSamples.stalledFalling))
    }

    @Test
    fun `a new record opens the records card, on the Strength tab`() {
        assertEquals(FindingTarget.Analysis(AnalysisCard.RECORDS), findingTarget(OverviewSamples.newRecord))
        assertEquals(ProgressPage.STRENGTH, pageOf(AnalysisCard.RECORDS))
    }

    @Test
    fun `a performance drop opens the trend card, on the Strength tab`() {
        val drop = Finding.PerformanceDrop(machines = listOf(ProgressSamples.machine(1, "Leg press", MuscleGroup.LEGS)))

        assertEquals(FindingTarget.Analysis(AnalysisCard.TREND), findingTarget(drop))
        assertEquals(ProgressPage.STRENGTH, pageOf(AnalysisCard.TREND))
    }
}
