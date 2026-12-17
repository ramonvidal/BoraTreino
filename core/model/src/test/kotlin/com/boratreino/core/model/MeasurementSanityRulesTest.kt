package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Warnings only: an unlikely tape or weigh-in value asks the owner to confirm; nothing is blocked. */
class MeasurementSanityRulesTest {

    // Tape ranges

    @Test
    fun `each tape type has its plausible range in centimetres`() {
        assertEquals(25.0..60.0, MeasurementSanityRules.range(MeasurementType.NECK))
        assertEquals(60.0..180.0, MeasurementSanityRules.range(MeasurementType.CHEST))
        assertEquals(50.0..200.0, MeasurementSanityRules.range(MeasurementType.WAIST))
        assertEquals(60.0..200.0, MeasurementSanityRules.range(MeasurementType.HIPS))
        assertEquals(15.0..70.0, MeasurementSanityRules.range(MeasurementType.ARM))
        assertEquals(30.0..100.0, MeasurementSanityRules.range(MeasurementType.THIGH))
        assertEquals(20.0..60.0, MeasurementSanityRules.range(MeasurementType.CALF))
    }

    @Test
    fun `a calf just outside 20 to 60 cm is unlikely and a calf of 38 cm with no previous value is not`() {
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.CALF, 19.9, null))
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.CALF, 60.1, null))
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.CALF, 38.0, null))
    }

    @Test
    fun `a value inside the range is not unlikely when there is no previous value`() {
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.NECK, 38.0, null))
    }

    @Test
    fun `the range ends are plausible`() {
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.NECK, 25.0, null))
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.NECK, 60.0, null))
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.WAIST, 200.0, null))
    }

    @Test
    fun `a value just outside the range is unlikely`() {
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.NECK, 24.9, null))
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.NECK, 60.1, null))
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.THIGH, 29.9, null))
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.ARM, 70.1, null))
    }

    @Test
    fun `a typo such as 510 for 51 is unlikely`() {
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.WAIST, 510.0, null))
    }

    // 15 % change from the previous tape value

    @Test
    fun `a change of exactly 15 percent is not unlikely`() {
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.WAIST, 115.0, 100.0))
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.WAIST, 85.0, 100.0))
    }

    @Test
    fun `a change over 15 percent is unlikely in either direction`() {
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.WAIST, 115.1, 100.0))
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.WAIST, 84.9, 100.0))
    }

    @Test
    fun `the change is measured from the previous value`() {
        // 15 % of 150 is 22.5: 172.5 is exactly that far up, 172.6 is over it.
        assertFalse(MeasurementSanityRules.isUnlikely(MeasurementType.CHEST, 172.5, 150.0))
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.CHEST, 172.6, 150.0))
    }

    @Test
    fun `an out of range value is unlikely even when it matches the previous one`() {
        assertTrue(MeasurementSanityRules.isUnlikely(MeasurementType.NECK, 61.0, 61.0))
    }

    // Weight

    @Test
    fun `weights from 30 to 300 kg are plausible`() {
        assertFalse(MeasurementSanityRules.isUnlikelyWeight(30.0, null))
        assertFalse(MeasurementSanityRules.isUnlikelyWeight(300.0, null))
        assertFalse(MeasurementSanityRules.isUnlikelyWeight(80.0, null))
    }

    @Test
    fun `weights just outside 30 to 300 kg are unlikely`() {
        assertTrue(MeasurementSanityRules.isUnlikelyWeight(29.9, null))
        assertTrue(MeasurementSanityRules.isUnlikelyWeight(300.1, null))
    }

    @Test
    fun `a weight change of exactly 8 percent is not unlikely`() {
        assertFalse(MeasurementSanityRules.isUnlikelyWeight(108.0, 100.0))
        assertFalse(MeasurementSanityRules.isUnlikelyWeight(92.0, 100.0))
    }

    @Test
    fun `a weight change over 8 percent is unlikely in either direction`() {
        assertTrue(MeasurementSanityRules.isUnlikelyWeight(108.1, 100.0))
        assertTrue(MeasurementSanityRules.isUnlikelyWeight(91.9, 100.0))
    }

    @Test
    fun `a typo such as 51 kg after 88 kg is unlikely`() {
        assertTrue(MeasurementSanityRules.isUnlikelyWeight(51.0, 88.0))
    }

    @Test
    fun `a weight without a previous one is only range checked`() {
        assertFalse(MeasurementSanityRules.isUnlikelyWeight(51.0, null))
    }
}
