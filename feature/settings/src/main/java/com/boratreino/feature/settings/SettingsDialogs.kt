package com.boratreino.feature.settings

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.BackupSummary
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

@Composable
internal fun WeightConfirmDialog(confirm: WeightConfirm, actions: SettingsActions) {
    val previous = confirm.previousKg
    val message = if (previous == null) {
        stringResource(R.string.settings_weight_confirm_message_first, confirm.kg.plain())
    } else {
        stringResource(R.string.settings_weight_confirm_message, confirm.kg.plain(), previous.plain())
    }
    AlertDialog(
        onDismissRequest = actions.onDismissWeight,
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = actions.onConfirmWeight, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(CoreUiR.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissWeight, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(CoreUiR.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(state: SettingsUiState, actions: SettingsActions) {
    val time = state.reminders.time
    val picker = rememberTimePickerState(
        initialHour = time.hour,
        initialMinute = time.minute,
        is24Hour = state.is24Hour,
    )
    AlertDialog(
        onDismissRequest = actions.onDismissTimePicker,
        title = { Text(stringResource(R.string.settings_time_picker_title)) },
        text = { TimePicker(state = picker) },
        confirmButton = {
            TextButton(
                onClick = { actions.onSetReminderTime(LocalTime.of(picker.hour, picker.minute)) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(CoreUiR.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissTimePicker, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(CoreUiR.string.cancel))
            }
        },
    )
}

@Composable
internal fun ImportDialog(summary: BackupSummary, actions: SettingsActions) {
    val numbers = remember { NumberFormat.getIntegerInstance() }
    val counts = stringResource(
        R.string.settings_import_counts,
        pluralStringResource(R.plurals.settings_import_machines, summary.machines, numbers.format(summary.machines)),
        pluralStringResource(R.plurals.settings_import_routines, summary.routines, numbers.format(summary.routines)),
        pluralStringResource(R.plurals.settings_import_trainings, summary.sessions, numbers.format(summary.sessions)),
        pluralStringResource(R.plurals.settings_import_sets, summary.sets, numbers.format(summary.sets)),
    )
    val range = remember(summary) { dateRange(summary.firstDay, summary.lastDay) }
    val message = if (range == null) {
        stringResource(R.string.settings_import_message, counts)
    } else {
        stringResource(R.string.settings_import_message_dates, counts, range)
    }
    AlertDialog(
        onDismissRequest = actions.onDismissImport,
        title = { Text(stringResource(R.string.settings_import_title)) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = actions.onConfirmImport, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.settings_import_replace))
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissImport, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(CoreUiR.string.cancel))
            }
        },
    )
}

/** "2 Sep – 2 Nov 2026", "2 Nov 2026" for one day, null for an empty backup. */
private fun dateRange(first: LocalDate?, last: LocalDate?): String? {
    if (first == null || last == null) return null
    val locale = Locale.getDefault()
    val full = DateTimeFormatter.ofPattern("d MMM yyyy", locale)
    if (first == last) return last.format(full)
    val start = if (first.year == last.year) {
        first.format(DateTimeFormatter.ofPattern("d MMM", locale))
    } else {
        first.format(full)
    }
    return "$start – ${last.format(full)}"
}
