package com.boratreino.feature.progress

import com.boratreino.core.model.EnergyHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which Analysis cards a state shows, and in which order. */
class AnalysisCardsTest {
    @Test
    fun `a full period lists its cards section by section in the order of the Analysis chips`() {
        assertEquals(
            listOf(
                AnalysisCard.MUSCLE_SETS,
                AnalysisCard.BODY_MAP,
                AnalysisCard.MUSCLES,
                AnalysisCard.RECENCY,
                AnalysisCard.WEEKLY_VOLUME,
                AnalysisCard.RECORDS,
                AnalysisCard.REP_RANGES,
                AnalysisCard.RELATIVE_STRENGTH,
                AnalysisCard.ENERGY,
                AnalysisCard.MEASUREMENTS,
            ),
            analysisCards(StatsSamples.state()),
        )
    }

    @Test
    fun `the trend card, a Highlights card, comes last when the report has trends`() {
        assertEquals(AnalysisCard.TREND, analysisCards(StatsSamples.state(StatsSamples.fullWithTrends)).last())
    }

    @Test
    fun `the Analysis has the consolidated set of cards`() {
        assertEquals(
            listOf(
                "TREND", "WORKLOAD", "PATTERNS", "BALANCE", "RECORDS", "REP_RANGES", "STRENGTH_VS_WEIGHT",
                "RELATIVE_STRENGTH", "MUSCLE_SETS", "BODY_MAP", "MUSCLES", "RECENCY", "WEEKLY_VOLUME", "ENERGY",
                "CARDIO", "MEASUREMENTS", "PROPORTIONS", "BODY_COMPOSITION",
            ),
            AnalysisCard.entries.map { it.name },
        )
    }

    @Test
    fun `the energy card is listed right after the strength cards when there are energy points`() {
        val cards = analysisCards(StatsSamples.state())

        assertEquals(cards.indexOf(AnalysisCard.RELATIVE_STRENGTH) + 1, cards.indexOf(AnalysisCard.ENERGY))
    }

    @Test
    fun `without an energy history there is no energy card`() {
        assertFalse(AnalysisCard.ENERGY in analysisCards(StatsSamples.state(energy = null)))
    }

    @Test
    fun `an energy history without points has no energy card`() {
        val none = EnergyHistory(points = emptyList(), last7AverageKcal = null, last28AverageKcal = null, averageBurnKcal = null, trainedDays = 0)

        assertFalse(AnalysisCard.ENERGY in analysisCards(StatsSamples.state(energy = none)))
    }

    @Test
    fun `an empty period lists only the measurements card`() {
        assertEquals(listOf(AnalysisCard.MEASUREMENTS), analysisCards(StatsSamples.state(StatsSamples.empty)))
    }

    @Test
    fun `before the first report no card is listed`() {
        assertEquals(emptyList<AnalysisCard>(), analysisCards(StatsUiState()))
    }

    @Test
    fun `a one week period keeps its records and the sets per muscle group`() {
        val cards = analysisCards(StatsSamples.state(StatsSamples.oneWeek))

        assertTrue(AnalysisCard.RECORDS in cards)
        assertTrue(AnalysisCard.MUSCLE_SETS in cards)
    }

    @Test
    fun `the cardio card comes right after the strength cards when there are cardio blocks and no energy`() {
        val cards = analysisCards(
            StatsSamples.state(StatsSamples.full.copy(cardioBlocks = Phase46Samples.cardioBlocks), energy = null),
        )

        assertEquals(cards.indexOf(AnalysisCard.RELATIVE_STRENGTH) + 1, cards.indexOf(AnalysisCard.CARDIO))
    }

    @Test
    fun `the cardio card comes after the energy card when both are shown`() {
        val cards = analysisCards(StatsSamples.state(StatsSamples.full.copy(cardioBlocks = Phase46Samples.cardioBlocks)))

        assertEquals(cards.indexOf(AnalysisCard.ENERGY) + 1, cards.indexOf(AnalysisCard.CARDIO))
    }

    @Test
    fun `the proportions card follows the measurements when there is a waist and hip series`() {
        val cards = analysisCards(StatsSamples.state(StatsSamples.full.copy(waistHip = Phase46Samples.waistHipWeekly)))

        assertEquals(cards.indexOf(AnalysisCard.MEASUREMENTS) + 1, cards.indexOf(AnalysisCard.PROPORTIONS))
    }
}
