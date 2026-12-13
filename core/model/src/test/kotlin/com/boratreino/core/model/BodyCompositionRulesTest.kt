package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** US Navy body fat from tape measurements, and the composition on a day. Values are the spec's formula worked by hand. */
class BodyCompositionRulesTest {
    private val day = LocalDate.of(2026, 1, 10)
    private val man = BodyProfile(Sex.MALE, 1990, 180, 80.0)

    private fun m(date: LocalDate, type: MeasurementType, valueCm: Double) =
        BodyMeasurement(date = date, type = type, valueCm = valueCm)

    private fun d(month: Int, dayOfMonth: Int): LocalDate = LocalDate.of(2026, month, dayOfMonth)

    // Navy formula

    @Test
    fun `a man of 180 cm with waist 100 and neck 38 is about 26 percent`() {
        // 86.010 log10(39.37 - 14.96) - 70.041 log10(70.87) + 36.76
        assertEquals(26.497278, BodyCompositionRules.bodyFatPercent(Sex.MALE, 180.0, 100.0, 38.0, null)!!, 0.001)
    }

    @Test
    fun `a woman of 165 cm with waist 80 neck 32 and hips 100 is about 33 percent`() {
        // 163.205 log10(80 + 100 - 32 in cm) - 97.684 log10(165 in cm) - 78.387, in inches
        assertEquals(32.672752, BodyCompositionRules.bodyFatPercent(Sex.FEMALE, 165.0, 80.0, 32.0, 100.0)!!, 0.001)
    }

    @Test
    fun `a woman without hips has no body fat`() {
        assertNull(BodyCompositionRules.bodyFatPercent(Sex.FEMALE, 165.0, 80.0, 32.0, null))
    }

    @Test
    fun `a waist no bigger than the neck has no body fat`() {
        assertNull(BodyCompositionRules.bodyFatPercent(Sex.MALE, 180.0, 38.0, 38.0, null))
        assertNull(BodyCompositionRules.bodyFatPercent(Sex.MALE, 180.0, 30.0, 38.0, null))
    }

    @Test
    fun `a very lean result is clamped up to 3 percent`() {
        // Raw formula value is about -44.9 for a 200 cm man with waist 60 and neck 50.
        assertEquals(3.0, BodyCompositionRules.bodyFatPercent(Sex.MALE, 200.0, 60.0, 50.0, null)!!, 0.0)
    }

    @Test
    fun `a very high result is clamped down to 60 percent`() {
        // Raw formula value is about 66.3 for a 150 cm man with waist 180 and neck 25.
        assertEquals(60.0, BodyCompositionRules.bodyFatPercent(Sex.MALE, 150.0, 180.0, 25.0, null)!!, 0.0)
    }

    // composition

    @Test
    fun `the composition splits an 80 kg man into fat and lean mass`() {
        val measurements = listOf(m(day, MeasurementType.WAIST, 100.0), m(day, MeasurementType.NECK, 38.0))
        val weights = listOf(WeightEntry(day, 80.0))

        val c = BodyCompositionRules.composition(man, measurements, weights, day)!!

        assertEquals(day, c.date)
        assertEquals(26.497278, c.bodyFatPercent, 0.001)
        assertEquals(21.197822, c.fatKg, 0.001)
        assertEquals(58.802178, c.leanKg, 0.001)
    }

    @Test
    fun `the composition needs a neck measurement`() {
        val measurements = listOf(m(day, MeasurementType.WAIST, 100.0))

        assertNull(BodyCompositionRules.composition(man, measurements, emptyList(), day))
    }

    @Test
    fun `the composition needs a waist measurement`() {
        val measurements = listOf(m(day, MeasurementType.NECK, 38.0))

        assertNull(BodyCompositionRules.composition(man, measurements, emptyList(), day))
    }

    @Test
    fun `a woman needs hips for the composition`() {
        val woman = BodyProfile(Sex.FEMALE, 1990, 165, 60.0)
        val measurements = listOf(m(day, MeasurementType.WAIST, 80.0), m(day, MeasurementType.NECK, 32.0))

        assertNull(BodyCompositionRules.composition(woman, measurements, emptyList(), day))
    }

    @Test
    fun `the newest tape measurement on or before the date is used`() {
        val measurements = listOf(
            m(day, MeasurementType.WAIST, 100.0),
            m(day, MeasurementType.NECK, 38.0),
            m(d(3, 1), MeasurementType.WAIST, 90.0),
        )

        val february = BodyCompositionRules.composition(man, measurements, emptyList(), d(2, 1))!!
        val mid = BodyCompositionRules.composition(man, measurements, emptyList(), d(3, 15))!!

        assertEquals(26.497278, february.bodyFatPercent, 0.001)
        assertEquals(19.927116, mid.bodyFatPercent, 0.001)
    }

    @Test
    fun `the weigh-in used is the newest on or before the date`() {
        val measurements = listOf(m(day, MeasurementType.WAIST, 100.0), m(day, MeasurementType.NECK, 38.0))
        val weights = listOf(WeightEntry(day, 80.0), WeightEntry(d(3, 1), 78.0))

        val c = BodyCompositionRules.composition(man, measurements, weights, d(2, 1))!!

        assertEquals(21.197822, c.fatKg, 0.001)
    }

    @Test
    fun `the profile weight is used when no weigh-in is on or before the date`() {
        val measurements = listOf(m(day, MeasurementType.WAIST, 100.0), m(day, MeasurementType.NECK, 38.0))
        val weights = listOf(WeightEntry(d(3, 1), 78.0))
        val heavier = BodyProfile(Sex.MALE, 1990, 180, 90.0)

        val c = BodyCompositionRules.composition(heavier, measurements, weights, d(2, 1))!!

        assertEquals(23.847550, c.fatKg, 0.001)
    }

    // history

    @Test
    fun `the history has one point per waist or neck date, oldest first`() {
        val measurements = listOf(
            m(d(3, 10), MeasurementType.NECK, 37.5),
            m(d(2, 15), MeasurementType.HIPS, 100.0),
            m(d(2, 10), MeasurementType.WAIST, 98.0),
            m(day, MeasurementType.WAIST, 100.0),
            m(day, MeasurementType.NECK, 38.0),
        )

        val points = BodyCompositionRules.history(man, measurements, emptyList())

        assertEquals(listOf(day, d(2, 10), d(3, 10)), points.map { it.date })
        assertEquals(26.497278, points.first().bodyFatPercent, 0.001)
    }

    @Test
    fun `a history date that cannot be computed is left out`() {
        val measurements = listOf(
            m(d(1, 1), MeasurementType.WAIST, 100.0),
            m(day, MeasurementType.WAIST, 100.0),
            m(day, MeasurementType.NECK, 38.0),
        )

        assertEquals(listOf(day), BodyCompositionRules.history(man, measurements, emptyList()).map { it.date })
    }

    @Test
    fun `no measurements give an empty history`() {
        assertEquals(emptyList<BodyComposition>(), BodyCompositionRules.history(man, emptyList(), emptyList()))
    }
}
