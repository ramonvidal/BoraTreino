package com.boratreino.feature.progress

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.BodyComposition
import com.boratreino.core.model.BodyCompositionRules
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.MeasurementRules
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.Sex
import com.boratreino.core.ui.formatKg
import java.time.LocalDate
import com.boratreino.core.ui.R as CoreUiR

/**
 * Pure: whether the body-composition card has something to say. It shows once a profile exists, or once a waist
 * or neck has been measured (then it says the profile is missing).
 */
internal fun hasBodyComposition(state: StatsUiState): Boolean =
    state.profile != null || state.measurements.any { it.type == MeasurementType.WAIST || it.type == MeasurementType.NECK }

/** Pure: the tape measurements the estimate still needs, in the order waist, neck, hips (hips for women only). */
internal fun missingForComposition(profile: BodyProfile, measurements: List<BodyMeasurement>): List<MeasurementType> {
    val needed = buildList {
        add(MeasurementType.WAIST)
        add(MeasurementType.NECK)
        if (profile.sex == Sex.FEMALE) add(MeasurementType.HIPS)
    }
    return needed.filter { MeasurementRules.latest(measurements, it) == null }
}

/** Pure: the newest date among the measurements the composition on [today] was computed from. */
internal fun compositionMeasuredOn(profile: BodyProfile, measurements: List<BodyMeasurement>, today: LocalDate): LocalDate? {
    val upTo = measurements.filter { !it.date.isAfter(today) }
    val types = buildList {
        add(MeasurementType.WAIST)
        add(MeasurementType.NECK)
        if (profile.sex == Sex.FEMALE) add(MeasurementType.HIPS)
    }
    return types.mapNotNull { MeasurementRules.latest(upTo, it)?.date }.maxOrNull()
}

/**
 * Body composition: the latest body fat percent and lean mass, a line of body fat over time and the daily protein
 * target. Without enough data it says once which measurements are missing, and the US Navy note shows only with an estimate.
 */
@Composable
internal fun BodyCompositionCard(state: StatsUiState, today: LocalDate, modifier: Modifier = Modifier) {
    val profile = state.profile
    val measurements = state.measurements
    StatsCard(stringResource(R.string.stats_body_comp_title), modifier) {
        if (profile == null) {
            MutedLine(stringResource(R.string.stats_body_comp_no_profile))
            return@StatsCard
        }
        val composition = remember(profile, measurements, state.weights, today) {
            BodyCompositionRules.composition(profile, measurements, state.weights, today)
        }
        val history = remember(profile, measurements, state.weights) {
            BodyCompositionRules.history(profile, measurements, state.weights)
        }
        if (composition == null) {
            val missing = missingForComposition(profile, measurements).map { it.label() }
            if (missing.isNotEmpty()) {
                MutedLine(stringResource(R.string.stats_body_comp_missing, missing.joinToString(", ")))
            }
        } else {
            CompositionNumbers(composition, compositionMeasuredOn(profile, measurements, today), today)
            if (history.size >= 2) {
                MeasurementChart(
                    values = history.map { it.bodyFatPercent },
                    name = stringResource(R.string.stats_body_comp_name),
                    digits = 1,
                    descriptionRes = R.string.stats_body_comp_chart,
                )
            }
        }
        val weightKg = state.bodyWeightKg ?: profile.weightKg
        val protein = BodyCompositionRules.proteinTarget(weightKg, composition)
        Text(
            stringResource(R.string.stats_protein_target, protein.grams, protein.minGrams, protein.maxGrams),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        MutedLine(
            stringResource(
                if (protein.fromLeanMass) R.string.stats_protein_from_lean else R.string.stats_protein_from_weight,
            ),
        )
        if (composition != null) MutedLine(stringResource(R.string.stats_body_comp_note))
    }
}

@Composable
private fun CompositionNumbers(composition: BodyComposition, measuredOn: LocalDate?, today: LocalDate) {
    Text(
        stringResource(R.string.stats_body_comp_fat, formatDecimal(composition.bodyFatPercent, 1)),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    Text(
        stringResource(
            R.string.stats_body_comp_masses,
            formatKg(composition.leanKg),
            formatKg(composition.fatKg),
        ),
        style = MaterialTheme.typography.bodyLarge,
    )
    if (measuredOn != null) {
        MutedLine(stringResource(R.string.stats_body_comp_date, formatShortDate(measuredOn, today)))
    }
}

@Composable
private fun MutedLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A measurement waiting for the owner's OK because [com.boratreino.core.model.MeasurementSanityRules] flagged it. */
internal data class UnlikelyMeasurement(val type: MeasurementType, val valueCm: Double, val previousCm: Double?)

/** A weight waiting for the owner's OK because [com.boratreino.core.model.MeasurementSanityRules] flagged it. */
internal data class UnlikelyWeight(val kg: Double, val previousKg: Double?)

/** "Save 51 cm for chest? Your last was 108 cm." with Save and Cancel; the value is not stored before Save. */
@Composable
internal fun UnlikelyMeasurementDialog(
    pending: UnlikelyMeasurement,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    UnlikelyValueDialog(
        value = stringResource(R.string.stats_measure_value, formatDecimal(pending.valueCm, 1)),
        name = pending.type.label().lowercase(),
        previous = pending.previousCm?.let { stringResource(R.string.stats_measure_value, formatDecimal(it, 1)) },
        onSave = onSave,
        onCancel = onCancel,
    )
}

/** The same dialog for a weight in kg. */
@Composable
internal fun UnlikelyWeightDialog(
    pending: UnlikelyWeight,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    UnlikelyValueDialog(
        value = stringResource(R.string.stats_weight_value, formatDecimal(pending.kg, 1)),
        name = stringResource(R.string.progress_metric_weight).lowercase(),
        previous = pending.previousKg?.let { stringResource(R.string.stats_weight_value, formatDecimal(it, 1)) },
        onSave = onSave,
        onCancel = onCancel,
    )
}

@Composable
private fun UnlikelyValueDialog(
    value: String,
    name: String,
    previous: String?,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val message = previous?.let {
        stringResource(R.string.stats_measure_unlikely_with_previous, value, name, it)
    } ?: stringResource(R.string.stats_measure_unlikely_no_previous, value, name)
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.stats_measure_unlikely_title)) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onSave, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(CoreUiR.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(CoreUiR.string.cancel))
            }
        },
    )
}
