package com.boratreino.core.model

import java.time.LocalDate
import kotlin.math.log10
import kotlin.math.roundToInt

/** Estimated body composition on [date]; the masses come from that day's weight. */
data class BodyComposition(val date: LocalDate, val bodyFatPercent: Double, val leanKg: Double, val fatKg: Double)

/** A daily protein goal in grams with its sensible range; [fromLeanMass] says which basis was used. */
data class ProteinTarget(val grams: Int, val minGrams: Int, val maxGrams: Int, val fromLeanMass: Boolean)

/** Body fat from tape measurements (US Navy formula) and the protein target. Plain Kotlin, no Android. */
object BodyCompositionRules {
    const val MIN_BODY_FAT_PERCENT = 3.0
    const val MAX_BODY_FAT_PERCENT = 60.0
    private const val CM_PER_INCH = 2.54

    const val LEAN_GRAMS_PER_KG = 2.0
    const val LEAN_MIN_GRAMS_PER_KG = 1.6
    const val LEAN_MAX_GRAMS_PER_KG = 2.4
    const val WEIGHT_GRAMS_PER_KG = 1.6
    const val WEIGHT_MIN_GRAMS_PER_KG = 1.2
    const val WEIGHT_MAX_GRAMS_PER_KG = 2.0
    private const val ROUND_TO_GRAMS = 5

    /**
     * US Navy body-fat percent, 3..60: lengths in inches (cm / 2.54). Male: 86.010 log10(waist - neck) - 70.041
     * log10(height) + 36.76. Female: 163.205 log10(waist + hips - neck) - 97.684 log10(height) - 78.387.
     * Null when [hipsCm] is missing for a woman or a log argument is not positive.
     */
    fun bodyFatPercent(sex: Sex, heightCm: Double, waistCm: Double, neckCm: Double, hipsCm: Double?): Double? {
        val height = heightCm / CM_PER_INCH
        val waist = waistCm / CM_PER_INCH
        val neck = neckCm / CM_PER_INCH
        if (!(height > 0.0)) return null
        val raw = when (sex) {
            Sex.MALE -> {
                val d = waist - neck
                if (!(d > 0.0)) return null
                86.010 * log10(d) - 70.041 * log10(height) + 36.76
            }
            Sex.FEMALE -> {
                val hips = (hipsCm ?: return null) / CM_PER_INCH
                val d = waist + hips - neck
                if (!(d > 0.0)) return null
                163.205 * log10(d) - 97.684 * log10(height) - 78.387
            }
        }
        if (!raw.isFinite()) return null
        return raw.coerceIn(MIN_BODY_FAT_PERCENT, MAX_BODY_FAT_PERCENT)
    }

    /**
     * The composition on [date] from each type's newest measurement on or before it (waist, neck, and hips for a
     * woman) and the weight of that day ([EnergyRules.weightOn]); null when something is missing.
     */
    fun composition(
        profile: BodyProfile,
        measurements: List<BodyMeasurement>,
        weights: List<WeightEntry>,
        date: LocalDate,
    ): BodyComposition? {
        val upTo = measurements.filter { !it.date.isAfter(date) }
        val waist = MeasurementRules.latest(upTo, MeasurementType.WAIST)?.valueCm ?: return null
        val neck = MeasurementRules.latest(upTo, MeasurementType.NECK)?.valueCm ?: return null
        val hips = MeasurementRules.latest(upTo, MeasurementType.HIPS)?.valueCm
        val percent = bodyFatPercent(profile.sex, profile.heightCm.toDouble(), waist, neck, hips) ?: return null
        val weight = EnergyRules.weightOn(profile, weights, date)
        val fat = weight * percent / 100.0
        return BodyComposition(date, percent, weight - fat, fat)
    }

    /** One composition per date that has a waist or neck measurement, oldest first; dates that cannot be computed are left out. */
    fun history(
        profile: BodyProfile,
        measurements: List<BodyMeasurement>,
        weights: List<WeightEntry>,
    ): List<BodyComposition> =
        measurements.filter { it.type == MeasurementType.WAIST || it.type == MeasurementType.NECK }
            .map { it.date }.distinct().sorted()
            .mapNotNull { composition(profile, measurements, weights, it) }

    /**
     * Daily protein goal. With a [composition]: 2.0 g per kg of lean mass (range 1.6..2.4); without: 1.6 g per kg
     * of body weight (range 1.2..2.0); all rounded to 5 g. Basis: Morton et al. 2018 (meta-analysis, gains plateau
     * near 1.6 g/kg of body weight), Helms et al. 2014 (2.3..3.1 g/kg of lean mass while cutting), and lean mass as
     * the basis because body weight overstates the need of people carrying more fat.
     */
    fun proteinTarget(weightKg: Double, composition: BodyComposition?): ProteinTarget {
        fun grams(perKg: Double, kg: Double) = (perKg * kg / ROUND_TO_GRAMS).roundToInt() * ROUND_TO_GRAMS
        return if (composition != null) {
            val k = composition.leanKg
            ProteinTarget(
                grams(LEAN_GRAMS_PER_KG, k), grams(LEAN_MIN_GRAMS_PER_KG, k), grams(LEAN_MAX_GRAMS_PER_KG, k), true,
            )
        } else {
            ProteinTarget(
                grams(WEIGHT_GRAMS_PER_KG, weightKg),
                grams(WEIGHT_MIN_GRAMS_PER_KG, weightKg),
                grams(WEIGHT_MAX_GRAMS_PER_KG, weightKg),
                false,
            )
        }
    }
}
