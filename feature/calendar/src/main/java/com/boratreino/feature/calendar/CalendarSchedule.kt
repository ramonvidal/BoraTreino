package com.boratreino.feature.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.shortLabel
import com.boratreino.core.ui.theme.Monolito
import java.time.DayOfWeek

/** "Rotation days": the days the rotation routines are trained, each routine's schedule. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleCard(state: CalendarUiState, actions: CalendarActions) {
    val rotationText = stringResource(R.string.calendar_in_rotation)
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = Monolito.Line)
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.calendar_rotation_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.calendar_rotation_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayOfWeek.values().forEach { day ->
                    BoraChip(
                        label = day.shortLabel(),
                        selected = day in state.trainingDays,
                        onClick = {
                            val next = if (day in state.trainingDays) state.trainingDays - day else state.trainingDays + day
                            actions.onTrainingDaysChange(next)
                        },
                    )
                }
            }
            state.routines.forEach { routine ->
                val schedule = if (routine.weekdays.isEmpty()) {
                    rotationText
                } else {
                    routine.weekdays.sorted().map { it.shortLabel() }.joinToString(", ")
                }
                Text(
                    "${routine.name} · $schedule",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                stringResource(R.string.calendar_rotation_pointer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
