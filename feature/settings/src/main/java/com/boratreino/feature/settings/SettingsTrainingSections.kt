package com.boratreino.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.RestTimerRules
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.SmallStepper
import com.boratreino.core.ui.shortLabel
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun GoalSection(state: SettingsUiState, actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_goal_title)) {
        val label = stringResource(R.string.settings_goal_label)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            SmallStepper(
                value = state.weeklyGoal.toString(),
                onMinus = { actions.onStepGoal(false) },
                onPlus = { actions.onStepGoal(true) },
                contentDescription = label,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RemindersSection(state: SettingsUiState, actions: SettingsActions) {
    val reminders = state.reminders
    val timeFormat = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()) }
    // Monday first keeps the row stable; the order of the week is not a setting.
    val days = remember { DayOfWeek.entries }
    SectionCard(stringResource(R.string.settings_reminders_title)) {
        SwitchRow(stringResource(R.string.settings_reminders_switch), reminders.enabled, actions.onRemindersEnabled)
        if (reminders.enabled) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = actions.onOpenTimePicker),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.settings_reminders_time),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    reminders.time.format(timeFormat),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                stringResource(R.string.settings_reminders_days),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                days.forEach { day ->
                    SettingsChip(day.shortLabel(), day in reminders.weekdays) { actions.onToggleWeekday(day) }
                }
            }
        }
    }
}

@Composable
internal fun WarmupSection(state: SettingsUiState, actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_warmup_title)) {
        SwitchRow(stringResource(R.string.settings_warmup_switch), state.warmupCalculator, actions.onWarmupCalculator)
        Hint(stringResource(R.string.settings_warmup_hint))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RestTimerSection(state: SettingsUiState, actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_rest_title)) {
        SwitchRow(stringResource(R.string.settings_rest_switch), state.restTimer.enabled, actions.onRestEnabled)
        if (state.restTimer.enabled) {
            SwitchRow(stringResource(R.string.settings_rest_beep), state.restTimer.beep, actions.onRestBeep)
            Text(
                stringResource(R.string.settings_rest_default),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RestTimerRules.OPTIONS.forEach { seconds ->
                    SettingsChip(
                        label = stringResource(R.string.settings_rest_seconds, seconds),
                        selected = state.restTimer.defaultSeconds == seconds,
                    ) { actions.onRestSeconds(seconds) }
                }
            }
            if (state.showRestAlarmWarning) RestAlarmWarning(state, actions)
            Text(
                stringResource(R.string.settings_rest_check),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BoraButton(
                text = stringResource(R.string.settings_rest_test),
                onClick = actions.onTestRestAlarm,
                modifier = Modifier.fillMaxWidth(),
                style = BoraButtonStyle.Tonal,
            )
            Hint(stringResource(R.string.settings_rest_test_hint))
            TextButton(onClick = actions.onOpenBatterySettings) {
                Text(stringResource(R.string.settings_rest_battery))
            }
            Hint(stringResource(R.string.settings_rest_battery_hint))
        }
        Hint(stringResource(R.string.settings_rest_hint))
    }
}

@Composable
private fun RestAlarmWarning(state: SettingsUiState, actions: SettingsActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!state.exactAlarmsAllowed) {
            RestAlarmWarningRow(
                stringResource(R.string.settings_rest_exact_off),
                stringResource(R.string.settings_rest_exact_allow),
                actions.onAllowExactAlarms,
            )
        }
        if (state.backgroundRestricted) {
            RestAlarmWarningRow(
                stringResource(R.string.settings_rest_restricted),
                stringResource(R.string.settings_rest_restricted_open),
                actions.onOpenAppSettings,
            )
        }
    }
}

@Composable
private fun RestAlarmWarningRow(text: String, button: String, onClick: () -> Unit) {
    // Stacked, not side by side: long warnings read better above a full-width button.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        BoraButton(text = button, onClick = onClick, style = BoraButtonStyle.Tonal, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun NotificationsSection(actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_notifications_title)) {
        // Stacked: the warning reads better above a full-width button.
        Text(
            stringResource(R.string.settings_notifications_off),
            style = MaterialTheme.typography.bodyLarge,
        )
        BoraButton(
            text = stringResource(R.string.settings_notifications_allow),
            onClick = actions.onAllowNotifications,
            style = BoraButtonStyle.Tonal,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
