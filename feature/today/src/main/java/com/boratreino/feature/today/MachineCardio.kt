package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import com.boratreino.core.ui.formatKg
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.CardioDraft
import com.boratreino.core.model.CardioField
import com.boratreino.core.model.CardioRules
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.Stepper
import java.text.NumberFormat
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

/** A stepper value for cardio: "-" when 0 (not logged). */
private fun cardioValue(value: Int, format: (Int) -> String = { it.toString() }): String =
    if (value > 0) format(value) else "-"

private fun kmValue(distanceM: Int): String = cardioValue(distanceM) { formatKg(it / 1000.0) }

/** A cardio stepper value that may be unset: "-" when null. */
private fun intensityValue(intensity: Double?): String =
    intensity?.let { formatIntensity(it, fixed = true) } ?: "-"

/** Intensity in the app locale: two decimals when [fixed] (stepper), else plain ("0.79", "12", "0.7"). */
private fun formatIntensity(intensity: Double, fixed: Boolean = false, locale: Locale = Locale.getDefault()): String =
    NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = if (fixed) 2 else 0
        maximumFractionDigits = 2
        isGroupingUsed = false
    }.format(intensity)

/** "45 min · 18.4 km · intensity 0.79 · 520 kcal": the non-empty parts, in the order the Log button names them. */
@Composable
private fun cardioLogText(d: CardioDraft): String {
    val parts = buildList {
        if (d.minutes > 0) add(stringResource(CoreUiR.string.cardio_minutes, d.minutes))
        if (d.distanceM > 0) add(stringResource(CoreUiR.string.cardio_km, formatKg(d.distanceM / 1000.0)))
        d.intensity?.let { add(stringResource(R.string.machine_cardio_intensity_part, formatIntensity(it))) }
        if (d.calories > 0) add(stringResource(CoreUiR.string.cardio_calories, d.calories))
    }
    return if (parts.isEmpty()) "-" else parts.joinToString(" · ")
}

/** "45 min · 520 kcal · 18.4 km · int. 0.79": a set row's text; unset parts are left out, nothing reads "-". */
@Composable
internal fun cardioRowText(d: CardioDraft): String {
    val parts = buildList {
        if (d.minutes > 0) add(stringResource(CoreUiR.string.cardio_minutes, d.minutes))
        if (d.calories > 0) add(stringResource(CoreUiR.string.cardio_calories, d.calories))
        if (d.distanceM > 0) add(stringResource(CoreUiR.string.cardio_km, formatKg(d.distanceM / 1000.0)))
        d.intensity?.let { add(stringResource(R.string.machine_cardio_intensity_short, formatIntensity(it))) }
    }
    return if (parts.isEmpty()) "-" else parts.joinToString(" · ")
}

/**
 * Minutes and distance, then intensity and calories, as a 2 x 2 grid. While [showDistance] is
 * false the distance slot holds the "Add distance" button. Shared by the log panel and the editor.
 */
@Composable
internal fun CardioSteppers(
    draft: CardioDraft,
    showDistance: Boolean,
    onShowDistance: () -> Unit,
    onMinutes: (up: Boolean) -> Unit,
    onCalories: (up: Boolean) -> Unit,
    onDistance: (up: Boolean) -> Unit,
    onIntensity: (up: Boolean) -> Unit,
    onOpenPad: (CardioField) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stepper(
            label = stringResource(R.string.today_minutes),
            value = cardioValue(draft.minutes),
            onMinus = { onMinutes(false) },
            onPlus = { onMinutes(true) },
            onValueClick = { onOpenPad(CardioField.MINUTES) },
            compact = true,
            valueClickLabel = stringResource(R.string.machine_type_value),
            modifier = Modifier.weight(1f),
        )
        if (showDistance) {
            Stepper(
                label = stringResource(R.string.today_distance),
                value = kmValue(draft.distanceM),
                onMinus = { onDistance(false) },
                onPlus = { onDistance(true) },
                onValueClick = { onOpenPad(CardioField.DISTANCE_KM) },
                compact = true,
                valueClickLabel = stringResource(R.string.machine_type_value),
                modifier = Modifier.weight(1f),
            )
        } else {
            Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                TextButton(onClick = onShowDistance, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.today_add_distance))
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stepper(
            label = stringResource(R.string.machine_cardio_intensity),
            value = intensityValue(draft.intensity),
            onMinus = { onIntensity(false) },
            onPlus = { onIntensity(true) },
            onValueClick = { onOpenPad(CardioField.INTENSITY) },
            compact = true,
            valueClickLabel = stringResource(R.string.machine_type_value),
            modifier = Modifier.weight(1f),
        )
        Stepper(
            label = stringResource(R.string.today_calories),
            value = cardioValue(draft.calories),
            onMinus = { onCalories(false) },
            onPlus = { onCalories(true) },
            onValueClick = { onOpenPad(CardioField.CALORIES) },
            compact = true,
            valueClickLabel = stringResource(R.string.machine_type_value),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun cardioFieldLabel(field: CardioField): String = stringResource(
    when (field) {
        CardioField.MINUTES -> R.string.today_minutes
        CardioField.DISTANCE_KM -> R.string.today_distance
        CardioField.CALORIES -> R.string.today_calories
        CardioField.INTENSITY -> R.string.machine_cardio_intensity
    },
)

/** The cardio bottom half: minutes / distance / intensity / calories steppers, then ONE Log button. No rest timer. */
@Composable
internal fun CardioLogPanel(state: MachineUiState, actions: MachineActions) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        tonalElevation = 0.dp,
        shadowElevation = 4.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CardioSteppers(
                draft = state.cardio,
                showDistance = state.cardioDistanceShown,
                onShowDistance = actions.onShowDistance,
                onMinutes = actions.onStepMinutes,
                onCalories = actions.onStepCalories,
                onDistance = actions.onStepDistance,
                onIntensity = actions.onStepIntensity,
                onOpenPad = actions.onOpenCardioPad,
            )
            BoraButton(
                text = stringResource(R.string.machine_log_cardio, cardioLogText(state.cardio)),
                onClick = actions.onLogCardio,
                enabled = CardioRules.canLog(state.cardio),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
