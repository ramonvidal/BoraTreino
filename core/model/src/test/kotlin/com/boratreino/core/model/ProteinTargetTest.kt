package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Daily protein goal: lean mass when there is a composition, body weight when there is not. Rounded to 5 g. */
class ProteinTargetTest {
    private val composition = BodyComposition(LocalDate.of(2026, 1, 10), bodyFatPercent = 20.0, leanKg = 65.0, fatKg = 15.0)

    @Test
    fun `with a composition the goal is 2 grams per kg of lean mass, from 1_6 to 2_4`() {
        // 2.0 x 65 = 130; 1.6 x 65 = 104 -> 105; 2.4 x 65 = 156 -> 155.
        assertEquals(ProteinTarget(130, 105, 155, fromLeanMass = true), BodyCompositionRules.proteinTarget(88.0, composition))
    }

    @Test
    fun `the lean mass is the basis even when the body weight is higher`() {
        val target = BodyCompositionRules.proteinTarget(weightKg = 88.0, composition = composition)

        assertEquals(130, target.grams)
    }

    @Test
    fun `without a composition the goal is 1_6 grams per kg of body weight, from 1_2 to 2_0`() {
        // 1.6 x 88 = 140.8 -> 140; 1.2 x 88 = 105.6 -> 105; 2.0 x 88 = 176 -> 175.
        assertEquals(ProteinTarget(140, 105, 175, fromLeanMass = false), BodyCompositionRules.proteinTarget(88.0, null))
    }

    @Test
    fun `the body weight goal is rounded to the nearest 5 grams`() {
        // 1.6 x 70 = 112 -> 110; 1.2 x 70 = 84 -> 85; 2.0 x 70 = 140 -> 140.
        assertEquals(ProteinTarget(110, 85, 140, fromLeanMass = false), BodyCompositionRules.proteinTarget(70.0, null))
    }

    @Test
    fun `the lean goal is rounded to the nearest 5 grams`() {
        val lean = composition.copy(leanKg = 67.5)

        // 2.0 x 67.5 = 135; 1.6 x 67.5 = 108 -> 110; 2.4 x 67.5 = 162 -> 160.
        assertEquals(ProteinTarget(135, 110, 160, fromLeanMass = true), BodyCompositionRules.proteinTarget(90.0, lean))
    }
}
