package com.boratreino.feature.progress

import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.TrendVerdict
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The pure helpers behind the Body tab and the quick card: tile columns, days since, the tiles and the weight trend. */
class BodyHelpersTest {
    private val today = LocalDate.of(2026, 11, 2)

    private fun weight(daysAgo: Long, kg: Double) = WeightEntry(today.minusDays(daysAgo), kg)

    private fun tape(id: Long, daysAgo: Long, type: MeasurementType, cm: Double) =
        BodyMeasurement(id = id, date = today.minusDays(daysAgo), type = type, valueCm = cm)

    // tileColumns

    @Test
    fun `the tiles are two to a row at the normal font size`() {
        assertEquals(2, tileColumns(1f))
        assertEquals(2, tileColumns(1.3f))
    }

    @Test
    fun `the tiles are two to a row just below a font scale of 1_5`() {
        assertEquals(2, tileColumns(1.49f))
    }

    @Test
    fun `the tiles are one to a row from a font scale of 1_5`() {
        assertEquals(1, tileColumns(1.5f))
        assertEquals(1, tileColumns(2f))
    }

    // daysSinceLastWeight

    @Test
    fun `with no weight there is no day count`() {
        assertNull(daysSinceLastWeight(emptyList(), today))
    }

    @Test
    fun `a weight logged today is zero days ago`() {
        assertEquals(0, daysSinceLastWeight(listOf(weight(0, 80.0)), today))
    }

    @Test
    fun `a weight logged yesterday is one day ago`() {
        assertEquals(1, daysSinceLastWeight(listOf(weight(1, 80.0)), today))
    }

    @Test
    fun `the days count from the newest entry, whatever the order of the list`() {
        val newestFirst = listOf(weight(6, 76.9), weight(20, 80.0))

        assertEquals(6, daysSinceLastWeight(newestFirst, today))
        assertEquals(6, daysSinceLastWeight(newestFirst.reversed(), today))
    }

    @Test
    fun `a weight dated after today is zero days ago, never negative`() {
        assertEquals(0, daysSinceLastWeight(listOf(WeightEntry(today.plusDays(2), 80.0)), today))
    }

    // measureTiles

    private val measurements = listOf(
        tape(1, 23, MeasurementType.WAIST, 85.0),
        tape(2, 1, MeasurementType.WAIST, 83.0),
        tape(3, 1, MeasurementType.CHEST, 100.0),
        tape(4, 62, MeasurementType.CALF, 38.0),
    )

    private val from = today.minusDays(27)

    @Test
    fun `there is one tile per measurement type, in enum order, even with no data`() {
        assertEquals(MeasurementType.entries.toList(), measureTiles(emptyList(), from).map { it.type })
        assertEquals(7, measureTiles(emptyList(), from).size)
    }

    @Test
    fun `a type never measured has a blank tile`() {
        val hips = measureTiles(measurements, from).first { it.type == MeasurementType.HIPS }

        assertEquals(MeasureTile(MeasurementType.HIPS, latestCm = null, changeCm = null, entriesInPeriod = 0), hips)
    }

    @Test
    fun `a tile has the newest value and the change over the period`() {
        val waist = measureTiles(measurements, from).first { it.type == MeasurementType.WAIST }

        assertEquals(83.0, waist.latestCm!!, 1e-9)
        assertEquals(-2.0, waist.changeCm!!, 1e-9)
        assertEquals(2, waist.entriesInPeriod)
    }

    @Test
    fun `one measurement in the period has a value and no change`() {
        val chest = measureTiles(measurements, from).first { it.type == MeasurementType.CHEST }

        assertEquals(MeasureTile(MeasurementType.CHEST, latestCm = 100.0, changeCm = null, entriesInPeriod = 1), chest)
    }

    @Test
    fun `an entry before the period shows as the latest value but not in the period`() {
        val calf = measureTiles(measurements, from).first { it.type == MeasurementType.CALF }

        assertEquals(MeasureTile(MeasurementType.CALF, latestCm = 38.0, changeCm = null, entriesInPeriod = 0), calf)
    }

    @Test
    fun `without a period start every entry counts`() {
        val all = measureTiles(measurements, null)

        assertEquals(1, all.first { it.type == MeasurementType.CALF }.entriesInPeriod)
        assertEquals(2, all.first { it.type == MeasurementType.WAIST }.entriesInPeriod)
    }

    @Test
    fun `the period start itself is inside the period`() {
        val onTheEdge = listOf(
            BodyMeasurement(id = 1, date = from, type = MeasurementType.ARM, valueCm = 36.0),
            BodyMeasurement(id = 2, date = today, type = MeasurementType.ARM, valueCm = 37.0),
        )

        val arm = measureTiles(onTheEdge, from).first { it.type == MeasurementType.ARM }

        assertEquals(2, arm.entriesInPeriod)
        assertEquals(1.0, arm.changeCm!!, 1e-9)
    }

    @Test
    fun `two entries on one day count once, the highest id wins`() {
        val sameDay = listOf(
            tape(1, 1, MeasurementType.NECK, 38.0),
            tape(2, 1, MeasurementType.NECK, 39.0),
        )

        val neck = measureTiles(sameDay, from).first { it.type == MeasurementType.NECK }

        assertEquals(1, neck.entriesInPeriod)
        assertEquals(39.0, neck.latestCm!!, 1e-9)
    }

    // weightTrend

    private fun weekly(vararg kg: Double): List<Pair<LocalDate, Double>> =
        kg.mapIndexed { index, value -> today.minusDays(28L - 7L * index) to value }

    @Test
    fun `a steady loss is falling, by the size of the weekly slope and never negative`() {
        val trend = weightTrend(weekly(80.0, 79.5, 79.0, 78.5, 78.0))!!

        assertEquals(TrendVerdict.FALLING, trend.verdict)
        assertEquals(0.5, trend.perWeekKg, 1e-6)
    }

    @Test
    fun `a steady gain is rising`() {
        val trend = weightTrend(weekly(78.0, 78.5, 79.0, 79.5, 80.0))!!

        assertEquals(TrendVerdict.RISING, trend.verdict)
        assertEquals(0.5, trend.perWeekKg, 1e-6)
    }

    @Test
    fun `a weight that wobbles around one value is a plateau`() {
        val trend = weightTrend(weekly(80.0, 80.4, 79.8, 80.3, 79.9))!!

        assertEquals(TrendVerdict.PLATEAU, trend.verdict)
        assertEquals(0.03, trend.perWeekKg, 0.005)
    }

    @Test
    fun `with no weights or two there is no trend`() {
        assertNull(weightTrend(emptyList()))
        assertNull(weightTrend(weekly(80.0, 79.0)))
    }

    @Test
    fun `three weights inside a week are too short for a verdict`() {
        val short = listOf(today.minusDays(4) to 80.0, today.minusDays(2) to 79.5, today to 79.0)

        assertNull(weightTrend(short))
    }

    @Test
    fun `three weights over two weeks are enough for a verdict`() {
        assertNotNull(weightTrend(listOf(today.minusDays(14) to 80.0, today.minusDays(7) to 79.5, today to 79.0)))
    }
}
