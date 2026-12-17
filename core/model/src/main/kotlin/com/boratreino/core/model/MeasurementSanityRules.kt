package com.boratreino.core.model

import kotlin.math.abs

/** Catches typos in a tape or scale value before it is saved: a warning, never a block. Plain Kotlin. */
object MeasurementSanityRules {
    /** A tape value that moves more than this from the previous one is unlikely. */
    const val MAX_TAPE_CHANGE_PERCENT = 15.0

    const val MIN_WEIGHT_KG = 30.0
    const val MAX_WEIGHT_KG = 300.0
    const val MAX_WEIGHT_CHANGE_PERCENT = 8.0

    /** Plausible range in centimetres per type. */
    fun range(type: MeasurementType): ClosedFloatingPointRange<Double> = when (type) {
        MeasurementType.NECK -> 25.0..60.0
        MeasurementType.CHEST -> 60.0..180.0
        MeasurementType.WAIST -> 50.0..200.0
        MeasurementType.HIPS -> 60.0..200.0
        MeasurementType.ARM -> 15.0..70.0
        MeasurementType.THIGH -> 30.0..100.0
        MeasurementType.CALF -> 20.0..60.0
    }

    fun isUnlikely(type: MeasurementType, valueCm: Double, previousCm: Double?): Boolean =
        valueCm !in range(type) || changedTooMuch(valueCm, previousCm, MAX_TAPE_CHANGE_PERCENT)

    fun isUnlikelyWeight(kg: Double, previousKg: Double?): Boolean =
        kg < MIN_WEIGHT_KG || kg > MAX_WEIGHT_KG || changedTooMuch(kg, previousKg, MAX_WEIGHT_CHANGE_PERCENT)

    private fun changedTooMuch(value: Double, previous: Double?, percent: Double): Boolean =
        previous != null && previous > 0.0 && abs(value - previous) / previous * 100.0 > percent
}
