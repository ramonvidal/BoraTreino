package com.boratreino.feature.progress

import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Measurements card's choices (weight first, then the tape types) and the weight helpers, on the plain JVM. */
class MeasureChoiceTest {
    private val today = LocalDate.of(2026, 11, 2)

    private fun weight(daysAgo: Long, kg: Double) = WeightEntry(today.minusDays(daysAgo), kg)

    // The choices

    @Test
    fun `weight comes first, then the tape types in their order`() {
        val expected = listOf(MeasureChoice.Weight) + listOf(
            MeasurementType.WAIST,
            MeasurementType.HIPS,
            MeasurementType.CHEST,
            MeasurementType.ARM,
            MeasurementType.THIGH,
            MeasurementType.CALF,
            MeasurementType.NECK,
        ).map { MeasureChoice.Tape(it) }

        assertEquals(expected, MeasureChoice.all)
    }

    @Test
    fun `the keys are WEIGHT and the type name`() {
        assertEquals("WEIGHT", MeasureChoice.Weight.key)
        assertEquals("CALF", MeasureChoice.Tape(MeasurementType.CALF).key)
    }

    @Test
    fun `every choice is found again by its key`() {
        MeasureChoice.all.forEach { assertEquals(it, MeasureChoice.fromKey(it.key)) }
    }

    @Test
    fun `an unknown or missing key is null`() {
        assertNull(MeasureChoice.fromKey("BICEPS"))
        assertNull(MeasureChoice.fromKey(null))
    }

    // Clamping and the start value

    @Test
    fun `a weight is rounded to a tenth`() {
        assertEquals(82.4, clampWeightKg(82.43), 1e-9)
        assertEquals(82.5, clampWeightKg(82.46), 1e-9)
    }

    @Test
    fun `a weight stays between 30 and 300 kg`() {
        assertEquals(30.0, clampWeightKg(10.0), 1e-9)
        assertEquals(300.0, clampWeightKg(450.0), 1e-9)
    }

    @Test
    fun `the start is the latest weight, else the profile weight, else 75 kg`() {
        val entries = listOf(weight(9, 90.0), weight(1, 82.4))

        assertEquals(82.4, weightStart(entries, 70.0), 1e-9)
        assertEquals(70.0, weightStart(emptyList(), 70.0), 1e-9)
        assertEquals(75.0, weightStart(emptyList(), null), 1e-9)
    }

    // The previous weight

    @Test
    fun `the previous weight is the newest entry on another day than today`() {
        val entries = listOf(WeightEntry(today, 83.0), weight(3, 82.0), weight(10, 85.0))

        assertEquals(82.0, previousWeightKg(entries, today)!!, 1e-9)
    }

    @Test
    fun `with only today's entry there is no previous weight`() {
        assertNull(previousWeightKg(listOf(WeightEntry(today, 83.0)), today))
        assertNull(previousWeightKg(emptyList(), today))
    }

    // Series, change and history

    @Test
    fun `the series is oldest first and starts at from`() {
        val entries = listOf(weight(1, 82.0), weight(30, 85.0), weight(60, 88.0))

        val series = weightSeries(entries, today.minusDays(40))

        assertEquals(listOf(today.minusDays(30) to 85.0, today.minusDays(1) to 82.0), series)
        assertEquals(3, weightSeries(entries, null).size)
        assertEquals(88.0, weightSeries(entries, null).first().second, 1e-9)
    }

    @Test
    fun `the change is last minus first and needs two points`() {
        val series = listOf(today.minusDays(9) to 84.0, today to 82.4)

        assertEquals(-1.6, weightChange(series)!!, 1e-9)
        assertNull(weightChange(series.take(1)))
        assertNull(weightChange(emptyList()))
    }

    @Test
    fun `the history is the last five entries, newest first`() {
        val entries = (1L..7L).map { weight(it, 70.0 + it) }

        val history = weightHistory(entries.shuffled())

        assertEquals((1L..5L).map { today.minusDays(it) }, history.map { it.date })
    }

    // The default choice

    @Test
    fun `weight is the default choice when there is any weight`() {
        val tape = BodyMeasurement(id = 1, date = today, type = MeasurementType.ARM, valueCm = 35.0)

        assertEquals(MeasureChoice.Weight, defaultMeasureChoice(listOf(weight(1, 82.0)), listOf(tape)))
    }

    @Test
    fun `without weights the default is the first tape type with data, the waist when empty`() {
        val tape = BodyMeasurement(id = 1, date = today, type = MeasurementType.ARM, valueCm = 35.0)

        assertEquals(MeasureChoice.Tape(MeasurementType.ARM), defaultMeasureChoice(emptyList(), listOf(tape)))
        assertEquals(MeasureChoice.Tape(MeasurementType.WAIST), defaultMeasureChoice(emptyList(), emptyList()))
    }
}
