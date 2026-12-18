package com.boratreino.feature.progress

import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.Sex
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate

/**
 * Body data for the Summary quick card and the Body tab, on top of [OverviewSamples] (today is 2 Nov 2026, the period
 * starts 90 days earlier): four weights falling from 80 to 76.9 kg, tape measures of four types, and a profile.
 */
internal object BodyTabSamples {
    val today: LocalDate = OverviewSamples.today

    /** Newest first, as stored. Four entries over 21 days: enough for a sure trend. */
    val weights: List<WeightEntry> = listOf(
        WeightEntry(today.minusDays(6), 76.9),
        WeightEntry(today.minusDays(13), 77.4),
        WeightEntry(today.minusDays(20), 78.2),
        WeightEntry(today.minusDays(27), 80.0),
    )

    private fun tape(id: Long, daysAgo: Long, type: MeasurementType, cm: Double) =
        BodyMeasurement(id = id, date = today.minusDays(daysAgo), type = type, valueCm = cm)

    /**
     * Newest date first. Waist two entries (82.5, was 84.5: -2 cm), chest one entry, arm two (36.5, was 36: +0.5 cm),
     * calf one entry from before the period (so its tile says "No entry in the period"). Hips, thigh and neck were
     * never measured.
     */
    val measurements: List<BodyMeasurement> = listOf(
        tape(1, 2, MeasurementType.WAIST, 82.5),
        tape(2, 2, MeasurementType.CHEST, 104.0),
        tape(3, 3, MeasurementType.ARM, 36.5),
        tape(4, 20, MeasurementType.ARM, 36.0),
        tape(5, 25, MeasurementType.WAIST, 84.5),
        tape(6, 120, MeasurementType.CALF, 38.0),
    )

    val profile = BodyProfile(sex = Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 76.9)

    /** The owner's case with a body: weights, measures and a profile, and an energy estimate, so the Estimates row is there too. */
    fun state(
        weights: List<WeightEntry> = this.weights,
        measurements: List<BodyMeasurement> = this.measurements,
    ): StatsUiState = OverviewSamples.state(measurements = measurements).copy(
        weights = weights,
        bodyWeightKg = weights.maxByOrNull { it.date }?.kg,
        profile = profile,
        energy = StatsSamples.energyHistory,
    )
}
