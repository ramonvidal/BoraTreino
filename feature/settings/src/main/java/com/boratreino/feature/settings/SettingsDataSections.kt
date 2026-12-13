package com.boratreino.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun HealthSection(health: HealthCardState, actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_health_title)) {
        Hint(stringResource(R.string.settings_health_hint))
        when (health) {
            HealthCardState.Hidden -> Unit
            HealthCardState.NeedsInstall -> {
                Hint(stringResource(R.string.settings_health_missing))
                BoraButton(
                    text = stringResource(R.string.settings_health_get),
                    onClick = actions.onGetHealthConnect,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            HealthCardState.Off, HealthCardState.PermissionDenied, HealthCardState.On -> {
                SwitchRow(
                    stringResource(R.string.settings_health_switch),
                    health == HealthCardState.On,
                    actions.onHealthChange,
                )
                if (health == HealthCardState.PermissionDenied) {
                    Text(
                        stringResource(R.string.settings_health_denied),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BackupSection(actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_backup_title)) {
        Hint(stringResource(R.string.settings_backup_hint))
        BoraButton(
            text = stringResource(R.string.settings_backup_export),
            onClick = actions.onExport,
            modifier = Modifier.fillMaxWidth(),
        )
        BoraButton(
            text = stringResource(R.string.settings_backup_import),
            onClick = actions.onImport,
            modifier = Modifier.fillMaxWidth(),
            style = BoraButtonStyle.Tonal,
        )
    }
}

@Composable
internal fun AutoBackupSection(card: AutoBackupCardState, actions: SettingsActions) {
    SectionCard(stringResource(R.string.settings_auto_backup_title)) {
        SwitchRow(stringResource(R.string.settings_auto_backup_switch), card.enabled, actions.onAutoBackupChange)
        if (card.enabled) {
            card.folderName?.let { Hint(stringResource(R.string.settings_auto_backup_folder, it)) }
            val last = card.lastBackup
            Hint(
                if (last == null) {
                    stringResource(R.string.settings_auto_backup_never)
                } else {
                    stringResource(R.string.settings_auto_backup_last, last.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
                },
            )
            if (card.failed) {
                Text(
                    stringResource(R.string.settings_auto_backup_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                BoraButton(
                    text = stringResource(R.string.settings_auto_backup_pick),
                    onClick = actions.onAutoBackupPickFolder,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            BoraButton(
                text = stringResource(R.string.settings_auto_backup_now),
                onClick = actions.onAutoBackupNow,
                modifier = Modifier.fillMaxWidth(),
                style = BoraButtonStyle.Tonal,
            )
        } else {
            Hint(stringResource(R.string.settings_auto_backup_hint))
        }
    }
}
