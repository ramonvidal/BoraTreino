package com.boratreino.feature.progress

import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * What the Measurements card and its log sheet are showing: body weight (kept in Settings' data, in kg) or one
 * of the tape measures (Room, in cm). Weight is the first chip. [key] is what the screen saves across rotation.
 */
internal sealed interface MeasureChoice {
    val key: String

    data object Weight : MeasureChoice {
        override val key: String = WEIGHT_KEY
    }

    data class Tape(val type: MeasurementType) : MeasureChoice {
        override val key: String get() = type.name
    }

    companion object {
        private const val WEIGHT_KEY = "WEIGHT"

        /** Weight first, then the tape measures in enum order. */
        val all: List<MeasureChoice> = listOf<MeasureChoice>(Weight) + MeasurementType.entries.map { Tape(it) }

        /** The choice saved under [key]; null for null or an unknown key. */
        fun fromKey(key: String?): MeasureChoice? = all.firstOrNull { it.key == key }
    }
}

internal const val WEIGHT_STEP_KG = 0.1
private const val STEPS_PER_KG = 10.0
internal const val WEIGHT_MIN_KG = 30.0
internal const val WEIGHT_MAX_KG = 300.0
internal const val WEIGHT_DEFAULT_KG = 75.0
private const val WEIGHT_HISTORY_ENTRIES = 5

/** [kg] rounded to 0.1 and kept within 30..300 kg; NaN becomes the minimum. */
internal fun clampWeightKg(kg: Double): Double {
    if (kg.isNaN()) return WEIGHT_MIN_KG
    // Divide by the steps per kg, not multiply by 0.1: 801 * 0.1 is 80.10000000000001.
    return (kg.coerceIn(WEIGHT_MIN_KG, WEIGHT_MAX_KG) * STEPS_PER_KG).roundToLong() / STEPS_PER_KG
}

/** Where the log sheet starts for weight: the latest entry, else the profile's weight, else 75 kg. */
internal fun weightStart(weights: List<WeightEntry>, profileWeightKg: Double?): Double =
    clampWeightKg(weights.maxByOrNull { it.date }?.kg ?: profileWeightKg ?: WEIGHT_DEFAULT_KG)

/** The newest entry, or null. [weights] is newest first as stored, but this does not rely on it. */
internal fun latestWeight(weights: List<WeightEntry>): WeightEntry? = weights.maxByOrNull { it.date }

/** The kg of the newest entry on a day other than [today]: what a new value is compared against. */
internal fun previousWeightKg(weights: List<WeightEntry>, today: LocalDate): Double? =
    weights.filter { it.date != today }.maxByOrNull { it.date }?.kg

/** The entries from [from] on (all when null), oldest first, as chart points. */
internal fun weightSeries(weights: List<WeightEntry>, from: LocalDate?): List<Pair<LocalDate, Double>> =
    weights.filter { from == null || it.date >= from }.sortedBy { it.date }.map { it.date to it.kg }

/** Last minus first of [series]; null for fewer than two points. */
internal fun weightChange(series: List<Pair<LocalDate, Double>>): Double? =
    if (series.size < 2) null else series.last().second - series.first().second

/** The last entries, newest first. */
internal fun weightHistory(weights: List<WeightEntry>): List<WeightEntry> =
    weights.sortedByDescending { it.date }.take(WEIGHT_HISTORY_ENTRIES)

/** The choice a fresh card shows: weight when there is any, else the first tape type with data, else the waist. */
internal fun defaultMeasureChoice(
    weights: List<WeightEntry>,
    measurements: List<com.boratreino.core.model.BodyMeasurement>,
): MeasureChoice =
    if (weights.isNotEmpty()) MeasureChoice.Weight else MeasureChoice.Tape(defaultMeasurementType(measurements))
