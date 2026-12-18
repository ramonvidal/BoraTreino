package com.boratreino.feature.progress

import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The check every save path runs before a value is written, and where "+ Measurement" starts. Plain JVM. */
class MeasurementLogTest {
    private val today = LocalDate.of(2026, 11, 2)

    private fun weight(daysAgo: Long, kg: Double) = WeightEntry(today.minusDays(daysAgo), kg)

    private fun tape(id: Long, daysAgo: Long, type: MeasurementType, cm: Double) =
        BodyMeasurement(id = id, date = today.minusDays(daysAgo), type = type, valueCm = cm)

    private fun check(
        choice: MeasureChoice,
        value: Double,
        weights: List<WeightEntry> = emptyList(),
        tapes: List<BodyMeasurement> = emptyList(),
    ) = checkSave(choice, value, weights, tapes, today)

    // Weight

    @Test
    fun `a weight close to the last one is ok`() {
        assertEquals(SaveCheck.Ok, check(MeasureChoice.Weight, 80.5, weights = listOf(weight(3, 80.0))))
    }

    @Test
    fun `a weight far from the last one is asked about, with the last value`() {
        assertEquals(
            SaveCheck.UnlikelyWeightValue(UnlikelyWeight(88.0, 80.0)),
            check(MeasureChoice.Weight, 88.0, weights = listOf(weight(3, 80.0))),
        )
    }

    @Test
    fun `a weight outside the plausible range is asked about even with no last value`() {
        assertEquals(SaveCheck.UnlikelyWeightValue(UnlikelyWeight(20.0, null)), check(MeasureChoice.Weight, 20.0))
        assertEquals(SaveCheck.UnlikelyWeightValue(UnlikelyWeight(320.0, null)), check(MeasureChoice.Weight, 320.0))
    }

    @Test
    fun `a first weight in the plausible range is ok`() {
        assertEquals(SaveCheck.Ok, check(MeasureChoice.Weight, 75.0))
    }

    @Test
    fun `the last weight is the newest one from another day, not today's own entry`() {
        val weights = listOf(weight(0, 79.0), weight(5, 80.0), weight(30, 70.0))

        assertEquals(
            SaveCheck.UnlikelyWeightValue(UnlikelyWeight(87.0, 80.0)),
            check(MeasureChoice.Weight, 87.0, weights = weights),
        )
    }

    @Test
    fun `with only today's weight stored there is no last value to compare against`() {
        assertEquals(SaveCheck.Ok, check(MeasureChoice.Weight, 87.0, weights = listOf(weight(0, 79.0))))
    }

    @Test
    fun `the last weight is the newest by date, whatever the order of the list`() {
        val weights = listOf(weight(30, 70.0), weight(5, 80.0))

        assertEquals(
            SaveCheck.UnlikelyWeightValue(UnlikelyWeight(88.0, 80.0)),
            check(MeasureChoice.Weight, 88.0, weights = weights),
        )
    }

    // Tape

    @Test
    fun `a tape value close to the last one is ok`() {
        val chest = listOf(tape(1, 3, MeasurementType.CHEST, 108.0))

        assertEquals(SaveCheck.Ok, check(MeasureChoice.Tape(MeasurementType.CHEST), 107.5, tapes = chest))
    }

    @Test
    fun `a tape value far from the last one is asked about, with the last value`() {
        val chest = listOf(tape(1, 3, MeasurementType.CHEST, 108.0))

        assertEquals(
            SaveCheck.UnlikelyTape(UnlikelyMeasurement(MeasurementType.CHEST, 90.0, 108.0)),
            check(MeasureChoice.Tape(MeasurementType.CHEST), 90.0, tapes = chest),
        )
    }

    @Test
    fun `a tape value outside the range of its type is asked about even with no last value`() {
        assertEquals(
            SaveCheck.UnlikelyTape(UnlikelyMeasurement(MeasurementType.WAIST, 20.0, null)),
            check(MeasureChoice.Tape(MeasurementType.WAIST), 20.0),
        )
    }

    @Test
    fun `the range depends on the type, a calf of 80 cm is unlikely and a thigh of 80 cm is not`() {
        assertEquals(
            SaveCheck.UnlikelyTape(UnlikelyMeasurement(MeasurementType.CALF, 80.0, null)),
            check(MeasureChoice.Tape(MeasurementType.CALF), 80.0),
        )
        assertEquals(SaveCheck.Ok, check(MeasureChoice.Tape(MeasurementType.THIGH), 80.0))
    }

    @Test
    fun `the last tape value is the newest of the same type, other types are ignored`() {
        val tapes = listOf(
            tape(1, 40, MeasurementType.CHEST, 100.0),
            tape(2, 3, MeasurementType.CHEST, 108.0),
            tape(3, 1, MeasurementType.WAIST, 82.0),
        )

        assertEquals(
            SaveCheck.UnlikelyTape(UnlikelyMeasurement(MeasurementType.CHEST, 90.0, 108.0)),
            check(MeasureChoice.Tape(MeasurementType.CHEST), 90.0, tapes = tapes),
        )
        assertEquals(SaveCheck.Ok, check(MeasureChoice.Tape(MeasurementType.HIPS), 95.0, tapes = tapes))
    }

    @Test
    fun `a tape value is checked against measurements, not against the weight`() {
        assertEquals(SaveCheck.Ok, check(MeasureChoice.Tape(MeasurementType.WAIST), 82.0, weights = listOf(weight(3, 80.0))))
    }

    // lastTapeType and quickMeasureChoice

    @Test
    fun `with no measurement there is no last tape type`() {
        assertNull(lastTapeType(emptyList()))
    }

    @Test
    fun `the last tape type is the one with the newest date`() {
        val tapes = listOf(
            tape(9, 10, MeasurementType.ARM, 36.0),
            tape(1, 2, MeasurementType.CHEST, 100.0),
            tape(5, 6, MeasurementType.WAIST, 83.0),
        )

        assertEquals(MeasurementType.CHEST, lastTapeType(tapes))
    }

    @Test
    fun `on one day the highest id is the last tape type`() {
        val tapes = listOf(
            tape(3, 2, MeasurementType.WAIST, 83.0),
            tape(4, 2, MeasurementType.THIGH, 58.0),
            tape(2, 2, MeasurementType.CHEST, 100.0),
        )

        assertEquals(MeasurementType.THIGH, lastTapeType(tapes))
    }

    @Test
    fun `the quick measurement starts on the waist when nothing was measured`() {
        assertEquals(MeasureChoice.Tape(MeasurementType.WAIST), quickMeasureChoice(emptyList()))
    }

    @Test
    fun `the quick measurement starts on the last type logged`() {
        val tapes = listOf(tape(1, 9, MeasurementType.WAIST, 83.0), tape(2, 2, MeasurementType.CALF, 38.0))

        assertEquals(MeasureChoice.Tape(MeasurementType.CALF), quickMeasureChoice(tapes))
    }
}
