package com.boratreino.feature.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.Machine
import com.boratreino.core.model.ProgressMetric
import com.boratreino.core.ui.MachineThumb
import com.boratreino.core.ui.formatKg
import com.boratreino.core.ui.theme.Numbers
import kotlin.math.roundToInt

/** Rows of the exercise list shown before "See all N exercises". */
internal const val EXERCISES_COLLAPSED = 6

/**
 * The exercise list of the Strength tab: one row per exercise (thumb, name, best and last trained, a sparkline and the
 * latest change), tapping opens it. Shows the first [EXERCISES_COLLAPSED] rows; "See all N exercises" expands in place.
 */
@Composable
internal fun ExerciseListCard(state: ProgressUiState, onOpen: (Long) -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rows = if (expanded) state.machines else state.machines.take(EXERCISES_COLLAPSED)
    StatsCard(stringResource(R.string.progress_machines), modifier) {
        Column {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val best = when (row.metric) {
                    ProgressMetric.WEIGHT, ProgressMetric.ONE_RM -> stringResource(R.string.progress_best_kg, formatKg(row.best))
                    ProgressMetric.REPS -> row.best.toInt().let { pluralStringResource(R.plurals.progress_best_reps, it, it) }
                    ProgressMetric.MINUTES -> stringResource(R.string.progress_best_minutes, row.best.toInt())
                    ProgressMetric.SPEED -> stringResource(R.string.progress_best_speed, formatSpeed(row.best))
                    ProgressMetric.INTENSITY -> stringResource(R.string.progress_best_intensity, formatIntensity(row.best))
                    ProgressMetric.DISTANCE -> stringResource(R.string.progress_best_distance, formatKm(row.best))
                    ProgressMetric.SECONDS -> stringResource(R.string.progress_best_seconds, row.best.toInt())
                    ProgressMetric.METRES -> stringResource(R.string.progress_best_metres, row.best.toInt())
                }
                val days = daysSince(row.lastTrained, state.today)
                val ago = if (days <= 0) stringResource(R.string.progress_today) else pluralStringResource(R.plurals.progress_days_ago, days, days)
                ExerciseRow(
                    machine = row.machine,
                    detail = stringResource(R.string.progress_detail_pair, best, ago),
                    metric = row.metric,
                    trend = row.trend,
                    changePercent = trendChangePercent(row.trend),
                    onClick = { onOpen(row.machine.id) },
                )
            }
        }
        if (!expanded && state.machines.size > EXERCISES_COLLAPSED) {
            TextButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.exercises_see_all, state.machines.size))
            }
        }
    }
}

/** Thumb, bold name, muted detail, a sparkline and the latest change as a coloured number. */
@Composable
private fun ExerciseRow(
    machine: Machine,
    detail: String,
    metric: ProgressMetric,
    trend: List<Double>,
    changePercent: Double?,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MachineThumb(machine = machine, size = 44.dp)
        Column(Modifier.weight(1f)) {
            Text(
                machine.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ExerciseSparkline(trend, trendDescription(metric, trend))
        ChangeNumber(changePercent)
    }
}

/** "+8 %" in the accent, "-3 %" in the error colour, "0" muted; blank when there is nothing to compare. */
@Composable
private fun ChangeNumber(percent: Double?) {
    val scheme = MaterialTheme.colorScheme
    if (percent == null) {
        Spacer(Modifier.width(48.dp))
        return
    }
    val rounded = percent.roundToInt()
    val color: Color = when {
        rounded > 0 -> scheme.primary
        rounded < 0 -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    Text(
        signedPercent(percent),
        style = MaterialTheme.typography.titleSmall.copy(fontFamily = Numbers),
        fontWeight = FontWeight.Medium,
        color = color,
        modifier = Modifier.widthIn(min = 56.dp),
        textAlign = TextAlign.End,
    )
}
