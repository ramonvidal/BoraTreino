package com.boratreino.feature.progress

import com.boratreino.core.model.Finding
import com.boratreino.core.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Test

/** A performance drop finding opens the Strength section of Analysis. */
class PerformanceDropFindingTest {
    private val drop = Finding.PerformanceDrop(
        machines = listOf(
            ProgressSamples.machine(1, "Leg press", MuscleGroup.LEGS),
            ProgressSamples.machine(3, "Lat pulldown", MuscleGroup.BACK),
            ProgressSamples.machine(5, "Biceps curl", MuscleGroup.ARMS),
        ),
    )

    @Test
    fun `a performance drop opens the strength card of Analysis`() {
        assertEquals(FindingTarget.Analysis(AnalysisCard.STRENGTH), findingTarget(drop))
    }
}
