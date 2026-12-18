package com.boratreino.feature.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.MeasurementRules
import com.boratreino.core.model.MeasurementSanityRules
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate

/** What the unlikely-value check says about a value about to be saved. */
internal sealed interface SaveCheck {
    /** Save it. */
    data object Ok : SaveCheck

    /** A tape value far from the last one or outside the plausible range: ask first. */
    data class UnlikelyTape(val pending: UnlikelyMeasurement) : SaveCheck

    /** A weight far from the last one or outside the plausible range: ask first. */
    data class UnlikelyWeightValue(val pending: UnlikelyWeight) : SaveCheck
}

/**
 * Pure: the check every save path runs ([MeasurementSanityRules.isUnlikely] for tape,
 * [MeasurementSanityRules.isUnlikelyWeight] for weight). The previous value is the latest tape value of the type, or the
 * newest weight on a day other than [today].
 */
internal fun checkSave(
    choice: MeasureChoice,
    value: Double,
    weights: List<WeightEntry>,
    measurements: List<BodyMeasurement>,
    today: LocalDate,
): SaveCheck = when (choice) {
    MeasureChoice.Weight -> {
        val previous = previousWeightKg(weights, today)
        if (MeasurementSanityRules.isUnlikelyWeight(value, previous)) {
            SaveCheck.UnlikelyWeightValue(UnlikelyWeight(value, previous))
        } else {
            SaveCheck.Ok
        }
    }
    is MeasureChoice.Tape -> {
        val previous = MeasurementRules.latest(measurements, choice.type)?.valueCm
        if (MeasurementSanityRules.isUnlikely(choice.type, value, previous)) {
            SaveCheck.UnlikelyTape(UnlikelyMeasurement(choice.type, value, previous))
        } else {
            SaveCheck.Ok
        }
    }
}

/** The tape type logged last (newest date, then highest id); null when there is no measurement. */
internal fun lastTapeType(measurements: List<BodyMeasurement>): MeasurementType? =
    measurements.maxWithOrNull(compareBy({ it.date }, { it.id }))?.type

/** Where "+ Measurement" starts: the last tape type logged, else the waist. */
internal fun quickMeasureChoice(measurements: List<BodyMeasurement>): MeasureChoice =
    MeasureChoice.Tape(lastTapeType(measurements) ?: MeasurementType.WAIST)

/**
 * The one place that logs weight and measurements for every tab: draws the log sheet and the confirm dialog for an
 * unlikely value, and returns the function that opens the sheet on an initial choice. Every save runs [checkSave];
 * the value is written (through [StatsActions]) before the sheet closes. [onSaved] gets the saved choice.
 */
@Composable
internal fun rememberMeasurementLogger(
    state: StatsUiState,
    actions: StatsActions,
    onSaved: (MeasureChoice) -> Unit = {},
): (MeasureChoice) -> Unit {
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    var unlikelyTape by remember { mutableStateOf<UnlikelyMeasurement?>(null) }
    var unlikelyWeight by remember { mutableStateOf<UnlikelyWeight?>(null) }
    val save: (MeasureChoice, Double) -> Unit = { choice, value ->
        when (choice) {
            MeasureChoice.Weight -> actions.onAddWeight(value)
            is MeasureChoice.Tape -> actions.onAddMeasurement(LocalDate.now(), choice.type, value)
        }
        onSaved(choice)
        openKey = null
        unlikelyTape = null
        unlikelyWeight = null
    }
    unlikelyTape?.let { pending ->
        UnlikelyMeasurementDialog(
            pending = pending,
            onSave = { save(MeasureChoice.Tape(pending.type), pending.valueCm) },
            onCancel = { unlikelyTape = null },
        )
    }
    unlikelyWeight?.let { pending ->
        UnlikelyWeightDialog(
            pending = pending,
            onSave = { save(MeasureChoice.Weight, pending.kg) },
            onCancel = { unlikelyWeight = null },
        )
    }
    MeasureChoice.fromKey(openKey)?.let { initial ->
        LogMeasurementSheet(
            measurements = state.measurements,
            initialChoice = initial,
            weights = state.weights,
            profileWeightKg = state.profile?.weightKg,
            onSave = { choice, value ->
                when (val check = checkSave(choice, value, state.weights, state.measurements, LocalDate.now())) {
                    SaveCheck.Ok -> save(choice, value)
                    is SaveCheck.UnlikelyTape -> unlikelyTape = check.pending
                    is SaveCheck.UnlikelyWeightValue -> unlikelyWeight = check.pending
                }
            },
            onDismiss = { openKey = null },
        )
    }
    return remember { { choice: MeasureChoice -> openKey = choice.key } }
}
