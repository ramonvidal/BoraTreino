package com.boratreino.feature.progress

import com.boratreino.core.model.AcwrStatus
import com.boratreino.core.model.BalanceStats
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.EnergyHistory
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.ProgressMetric
import com.boratreino.core.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which tab owns each card, what each tab lists and in which order, and where a card is on its tab. Plain JVM. */
class ProgressPagesTest {
    private val today = StatsSamples.today

    private val full = StatsSamples.state()
    private val withTrends = StatsSamples.state(StatsSamples.fullWithTrends)
    private val empty = StatsSamples.state(StatsSamples.empty)

    private val exercises = ProgressUiState(
        loaded = true,
        today = today,
        machines = listOf(
            MachineRow(ProgressSamples.legPress, ProgressMetric.WEIGHT, 100.0, today, listOf(90.0, 100.0)),
        ),
    )

    // pageOf

    @Test
    fun `every card is on the tab the spec gives it`() {
        val expected = mapOf(
            AnalysisCard.CARDIO to ProgressPage.SUMMARY,
            AnalysisCard.PATTERNS to ProgressPage.SUMMARY,
            AnalysisCard.WORKLOAD to ProgressPage.SUMMARY,
            AnalysisCard.MUSCLE_SETS to ProgressPage.MUSCLES,
            AnalysisCard.BODY_MAP to ProgressPage.MUSCLES,
            AnalysisCard.MUSCLES to ProgressPage.MUSCLES,
            AnalysisCard.WEEKLY_VOLUME to ProgressPage.MUSCLES,
            AnalysisCard.BALANCE to ProgressPage.MUSCLES,
            AnalysisCard.RECORDS to ProgressPage.STRENGTH,
            AnalysisCard.TREND to ProgressPage.STRENGTH,
            AnalysisCard.REP_RANGES to ProgressPage.STRENGTH,
            AnalysisCard.RELATIVE_STRENGTH to ProgressPage.STRENGTH,
            AnalysisCard.STRENGTH_VS_WEIGHT to ProgressPage.STRENGTH,
            AnalysisCard.MEASUREMENTS to ProgressPage.BODY,
            AnalysisCard.PROPORTIONS to ProgressPage.BODY,
            AnalysisCard.BODY_COMPOSITION to ProgressPage.BODY,
            AnalysisCard.ENERGY to ProgressPage.BODY,
        )

        AnalysisCard.entries.forEach { assertEquals("$it", expected.getValue(it), pageOf(it)) }
        assertEquals(AnalysisCard.entries.toSet(), expected.keys)
    }

    @Test
    fun `the recency card is gone, its days are on the rows of the sets card`() {
        assertFalse(AnalysisCard.entries.any { it.name == "RECENCY" })
    }

    @Test
    fun `the card ids are the consolidated set`() {
        assertEquals(
            listOf(
                "TREND", "WORKLOAD", "PATTERNS", "BALANCE", "RECORDS", "REP_RANGES", "STRENGTH_VS_WEIGHT",
                "RELATIVE_STRENGTH", "MUSCLE_SETS", "BODY_MAP", "MUSCLES", "WEEKLY_VOLUME", "ENERGY", "CARDIO",
                "MEASUREMENTS", "PROPORTIONS", "BODY_COMPOSITION",
            ),
            AnalysisCard.entries.map { it.name },
        )
    }

    // keyOf

    @Test
    fun `a card that has its own item is keyed by its name`() {
        listOf(
            AnalysisCard.MUSCLE_SETS, AnalysisCard.WEEKLY_VOLUME, AnalysisCard.BALANCE, AnalysisCard.RECORDS,
            AnalysisCard.TREND, AnalysisCard.REP_RANGES, AnalysisCard.CARDIO, AnalysisCard.PATTERNS,
            AnalysisCard.WORKLOAD, AnalysisCard.PROPORTIONS,
        ).forEach { assertEquals(it.name, keyOf(it)) }
    }

    @Test
    fun `the map and the muscle list live inside the sets card`() {
        assertEquals("MUSCLE_SETS", keyOf(AnalysisCard.BODY_MAP))
        assertEquals("MUSCLE_SETS", keyOf(AnalysisCard.MUSCLES))
    }

    @Test
    fun `the estimate cards live inside the Estimates row of their tab`() {
        listOf(
            AnalysisCard.RELATIVE_STRENGTH, AnalysisCard.STRENGTH_VS_WEIGHT, AnalysisCard.BODY_COMPOSITION,
            AnalysisCard.ENERGY,
        ).forEach { assertEquals("estimates", keyOf(it)) }
    }

    @Test
    fun `the measurements card lives under the tile grid`() {
        assertEquals("measure-grid", keyOf(AnalysisCard.MEASUREMENTS))
    }

    @Test
    fun `the item key constants are the strings the spec names`() {
        assertEquals("quick-body", ItemKey.QUICK_BODY)
        assertEquals("estimates", ItemKey.ESTIMATES)
    }

    // cardsOf

    @Test
    fun `with no report no tab has a card`() {
        ProgressPage.entries.forEach { assertEquals(emptyList<AnalysisCard>(), cardsOf(StatsUiState(), it)) }
    }

    @Test
    fun `a full period lists the cards of each tab, estimates last`() {
        assertEquals(emptyList<AnalysisCard>(), cardsOf(full, ProgressPage.SUMMARY))
        assertEquals(listOf(AnalysisCard.MUSCLE_SETS, AnalysisCard.WEEKLY_VOLUME), cardsOf(full, ProgressPage.MUSCLES))
        assertEquals(
            listOf(AnalysisCard.RECORDS, AnalysisCard.REP_RANGES, AnalysisCard.RELATIVE_STRENGTH),
            cardsOf(full, ProgressPage.STRENGTH),
        )
        assertEquals(
            listOf(AnalysisCard.MEASUREMENTS, AnalysisCard.ENERGY),
            cardsOf(full, ProgressPage.BODY),
        )
    }

    @Test
    fun `the trend card is on the Strength tab and comes before the rep ranges`() {
        assertEquals(
            listOf(AnalysisCard.RECORDS, AnalysisCard.TREND, AnalysisCard.REP_RANGES, AnalysisCard.RELATIVE_STRENGTH),
            cardsOf(withTrends, ProgressPage.STRENGTH),
        )
    }

    @Test
    fun `an empty period has no training card on any tab, but the Body tab keeps its cards`() {
        assertEquals(emptyList<AnalysisCard>(), cardsOf(empty, ProgressPage.SUMMARY))
        assertEquals(emptyList<AnalysisCard>(), cardsOf(empty, ProgressPage.MUSCLES))
        assertEquals(emptyList<AnalysisCard>(), cardsOf(empty, ProgressPage.STRENGTH))
        assertTrue(AnalysisCard.MEASUREMENTS in cardsOf(empty, ProgressPage.BODY))
    }

    @Test
    fun `the estimate cards are the present cards of the estimates row`() {
        assertEquals(listOf(AnalysisCard.RELATIVE_STRENGTH), estimateCardsOf(full, ProgressPage.STRENGTH))
        assertEquals(listOf(AnalysisCard.ENERGY), estimateCardsOf(full, ProgressPage.BODY))
        assertEquals(emptyList<AnalysisCard>(), estimateCardsOf(full, ProgressPage.SUMMARY))
        assertEquals(emptyList<AnalysisCard>(), estimateCardsOf(full, ProgressPage.MUSCLES))
    }

    @Test
    fun `without an energy history the body estimates are empty`() {
        assertEquals(emptyList<AnalysisCard>(), estimateCardsOf(StatsSamples.state(energy = null), ProgressPage.BODY))
    }

    @Test
    fun `an energy history without points is no estimate`() {
        val none = EnergyHistory(points = emptyList(), last7AverageKcal = null, last28AverageKcal = null, averageBurnKcal = null, trainedDays = 0)

        assertFalse(AnalysisCard.ENERGY in cardsOf(StatsSamples.state(energy = none), ProgressPage.BODY))
    }

    @Test
    fun `a profile or a waist or neck measurement makes the body composition an estimate`() {
        val profile = BodyProfile(sex = Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0)
        val neck = BodyMeasurement(id = 1, date = today, type = MeasurementType.NECK, valueCm = 40.0)

        assertFalse(AnalysisCard.BODY_COMPOSITION in cardsOf(full, ProgressPage.BODY))
        assertEquals(
            listOf(AnalysisCard.BODY_COMPOSITION, AnalysisCard.ENERGY),
            estimateCardsOf(full.copy(profile = profile), ProgressPage.BODY),
        )
        assertTrue(AnalysisCard.BODY_COMPOSITION in estimateCardsOf(full.copy(measurements = listOf(neck)), ProgressPage.BODY))
    }

    // pageItemKeys

    @Test
    fun `before the first report no tab has an item`() {
        ProgressPage.entries.forEach { assertEquals(emptyList<String>(), pageItemKeys(it, StatsUiState())) }
    }

    @Test
    fun `the Summary tab of a full period is the quick card then What matters now`() {
        assertEquals(listOf("quick-body", "now"), pageItemKeys(ProgressPage.SUMMARY, full))
    }

    @Test
    fun `the Summary tab with every section is in the order of the spec`() {
        val state = OverviewSamples.state(
            report = OverviewSamples.report.copy(
                cardioBlocks = Phase46Samples.cardioBlocks,
                workload = Phase46Samples.workload(AcwrStatus.OPTIMAL),
                patterns = Phase46Samples.patterns(),
            ),
        )

        assertEquals(
            listOf("quick-body", "now", "frequency", "habit", "CARDIO", "PATTERNS", "WORKLOAD"),
            pageItemKeys(ProgressPage.SUMMARY, state),
        )
    }

    @Test
    fun `the Summary tab leaves out the frequency and the habit tiles that have no data`() {
        val state = OverviewSamples.state(frequency = null, habit = null)

        assertEquals(listOf("quick-body", "now"), pageItemKeys(ProgressPage.SUMMARY, state))
    }

    @Test
    fun `an empty period keeps the quick card, shows the empty card and the frequency, and no habit tiles`() {
        val state = OverviewSamples.state(report = StatsSamples.empty)

        assertEquals(listOf("quick-body", "empty", "frequency"), pageItemKeys(ProgressPage.SUMMARY, state))
    }

    @Test
    fun `the quick card is first even with no training data at all`() {
        assertEquals("quick-body", pageItemKeys(ProgressPage.SUMMARY, empty).first())
        assertEquals("quick-body", pageItemKeys(ProgressPage.SUMMARY, StatsSamples.state(StatsSamples.oneWeekEmpty)).first())
    }

    @Test
    fun `the Muscles tab of a full period is the sets card then the weekly volume`() {
        assertEquals(listOf("MUSCLE_SETS", "WEEKLY_VOLUME"), pageItemKeys(ProgressPage.MUSCLES, full))
    }

    @Test
    fun `the Muscles tab adds the balance card when a pair has sets`() {
        val state = StatsSamples.state(StatsSamples.full.copy(balance = BodyInsightSamples.balance))

        assertEquals(listOf("MUSCLE_SETS", "WEEKLY_VOLUME", "BALANCE"), pageItemKeys(ProgressPage.MUSCLES, state))
    }

    @Test
    fun `the Muscles tab leaves out the balance card when no pair has sets`() {
        val state = StatsSamples.state(StatsSamples.full.copy(balance = BalanceStats(0, 0, 0, 0, 0, 0, 0)))

        assertFalse("BALANCE" in pageItemKeys(ProgressPage.MUSCLES, state))
    }

    @Test
    fun `an empty period has only the empty card on the Muscles tab`() {
        assertEquals(listOf("empty"), pageItemKeys(ProgressPage.MUSCLES, empty))
    }

    @Test
    fun `the Strength tab lists records, the strength summary, the trends, the rep ranges and the estimates`() {
        assertEquals(
            listOf("RECORDS", "strength-summary", "TREND", "REP_RANGES", "estimates"),
            pageItemKeys(ProgressPage.STRENGTH, withTrends),
        )
    }

    @Test
    fun `the exercise list sits after the strength summary and before the trends`() {
        assertEquals(
            listOf("RECORDS", "strength-summary", "exercises", "TREND", "REP_RANGES", "estimates"),
            pageItemKeys(ProgressPage.STRENGTH, withTrends, exercises),
        )
    }

    @Test
    fun `with no exercise rows there is no exercise list item`() {
        assertFalse("exercises" in pageItemKeys(ProgressPage.STRENGTH, withTrends, ProgressUiState(loaded = true)))
    }

    @Test
    fun `the Strength tab has no estimates row when no estimate card is present`() {
        val noWeightCard = StatsSamples.state(StatsSamples.full.copy(strengthNow = emptyList()))
            .copy(bodyWeightKg = 80.0)

        assertFalse("estimates" in pageItemKeys(ProgressPage.STRENGTH, noWeightCard))
    }

    @Test
    fun `an empty period on the Strength tab is the empty card, then the exercise list when there is one`() {
        assertEquals(listOf("empty"), pageItemKeys(ProgressPage.STRENGTH, empty))
        assertEquals(listOf("empty", "exercises"), pageItemKeys(ProgressPage.STRENGTH, empty, exercises))
    }

    @Test
    fun `the Body tab is the weight card, the tile grid and the estimates`() {
        assertEquals(listOf("weight", "measure-grid", "estimates"), pageItemKeys(ProgressPage.BODY, full))
    }

    @Test
    fun `the measurement detail is listed under the grid only when it is selected`() {
        assertEquals(
            listOf("weight", "measure-grid", "measure-detail", "estimates"),
            pageItemKeys(ProgressPage.BODY, full, measureDetail = true),
        )
        assertFalse("measure-detail" in pageItemKeys(ProgressPage.BODY, full, measureDetail = false))
    }

    @Test
    fun `the proportions card is between the grid and the estimates`() {
        val state = StatsSamples.state(StatsSamples.full.copy(waistHip = Phase46Samples.waistHipWeekly))

        assertEquals(
            listOf("weight", "measure-grid", "measure-detail", "PROPORTIONS", "estimates"),
            pageItemKeys(ProgressPage.BODY, state, measureDetail = true),
        )
    }

    @Test
    fun `the Body tab does not depend on training`() {
        assertEquals(listOf("weight", "measure-grid", "estimates"), pageItemKeys(ProgressPage.BODY, empty))
        assertEquals(
            listOf("weight", "measure-grid"),
            pageItemKeys(ProgressPage.BODY, StatsSamples.state(StatsSamples.empty, energy = null)),
        )
    }

    // scrollIndexOf

    @Test
    fun `a card is found at its index on its own tab`() {
        assertEquals(0, scrollIndexOf(AnalysisCard.MUSCLE_SETS, full))
        assertEquals(1, scrollIndexOf(AnalysisCard.WEEKLY_VOLUME, full))
        assertEquals(0, scrollIndexOf(AnalysisCard.RECORDS, full))
        assertEquals(2, scrollIndexOf(AnalysisCard.REP_RANGES, full))
    }

    @Test
    fun `the map and the muscle list are found at the sets card`() {
        assertEquals(0, scrollIndexOf(AnalysisCard.BODY_MAP, full))
        assertEquals(0, scrollIndexOf(AnalysisCard.MUSCLES, full))
    }

    @Test
    fun `the exercise list shifts the index of the cards after it`() {
        assertEquals(2, scrollIndexOf(AnalysisCard.TREND, withTrends))
        assertEquals(2, scrollIndexOf(AnalysisCard.TREND, withTrends, ProgressUiState(loaded = true)))
        assertEquals(3, scrollIndexOf(AnalysisCard.TREND, withTrends, exercises))
        assertEquals(4, scrollIndexOf(AnalysisCard.REP_RANGES, withTrends, exercises))
    }

    @Test
    fun `an estimate card is found at the estimates row`() {
        assertEquals(3, scrollIndexOf(AnalysisCard.RELATIVE_STRENGTH, full))
        assertEquals(2, scrollIndexOf(AnalysisCard.ENERGY, full))
    }

    @Test
    fun `the measurements card is found at the tile grid`() {
        assertEquals(1, scrollIndexOf(AnalysisCard.MEASUREMENTS, full))
    }

    @Test
    fun `a card that is not shown has no index`() {
        assertEquals(-1, scrollIndexOf(AnalysisCard.CARDIO, full))
        assertEquals(-1, scrollIndexOf(AnalysisCard.TREND, full))
        assertEquals(-1, scrollIndexOf(AnalysisCard.PROPORTIONS, full))
        assertEquals(-1, scrollIndexOf(AnalysisCard.MUSCLE_SETS, empty))
    }

    @Test
    fun `before the first report every card has no index`() {
        AnalysisCard.entries.forEach { assertEquals("$it", -1, scrollIndexOf(it, StatsUiState())) }
    }
}
