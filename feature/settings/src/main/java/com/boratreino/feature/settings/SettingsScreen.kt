package com.boratreino.feature.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.Sex
import com.boratreino.core.notify.NotificationPermission
import com.boratreino.core.notify.RestAlarmAccess
import com.boratreino.core.settings.AppLanguage
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.launch
import com.boratreino.core.ui.R as CoreUiR

/** What the Settings screen can ask for. */
internal data class SettingsActions(
    val onStepGoal: (up: Boolean) -> Unit = {},
    val onRemindersEnabled: (Boolean) -> Unit = {},
    val onToggleWeekday: (DayOfWeek) -> Unit = {},
    val onOpenTimePicker: () -> Unit = {},
    val onDismissTimePicker: () -> Unit = {},
    val onSetReminderTime: (LocalTime) -> Unit = {},
    val onRestEnabled: (Boolean) -> Unit = {},
    val onRestSeconds: (Int) -> Unit = {},
    val onRestBeep: (Boolean) -> Unit = {},
    val onWarmupCalculator: (Boolean) -> Unit = {},
    val onAllowNotifications: () -> Unit = {},
    val onExport: () -> Unit = {},
    val onImport: () -> Unit = {},
    val onConfirmImport: () -> Unit = {},
    val onDismissImport: () -> Unit = {},
    val onChooseLanguage: (AppLanguage) -> Unit = {},
    val onHealthChange: (Boolean) -> Unit = {},
    val onGetHealthConnect: () -> Unit = {},
    val onBodySex: (Sex) -> Unit = {},
    val onOpenBodyField: (BodyField) -> Unit = {},
    val onConfirmBodyValue: (String) -> Unit = {},
    val onDismissBodyField: () -> Unit = {},
    val onBodyGoalStep: (up: Boolean) -> Unit = {},
    val onShowEnergyEstimate: (Boolean) -> Unit = {},
    val onTestRestAlarm: () -> Unit = {},
    val onOpenBatterySettings: () -> Unit = {},
    val onAllowExactAlarms: () -> Unit = {},
    val onOpenAppSettings: () -> Unit = {},
    /** The switch: on asks for a folder first, off stops the backup. */
    val onAutoBackupChange: (Boolean) -> Unit = {},
    val onAutoBackupPickFolder: () -> Unit = {},
    val onAutoBackupNow: () -> Unit = {},
    val onConfirmWeight: () -> Unit = {},
    val onDismissWeight: () -> Unit = {},
)

@Composable
internal fun SettingsScreen(
    updatesCard: (@Composable () -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val stored by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val state = stored.copy(is24Hour = is24Hour)

    val savedText = stringResource(R.string.settings_backup_saved)
    val importedText = stringResource(R.string.settings_backup_imported)
    val invalidText = stringResource(R.string.settings_backup_invalid)
    val tooNewText = stringResource(R.string.settings_backup_too_new)
    val failedText = stringResource(CoreUiR.string.error_generic)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val text = when (event) {
                SettingsEvent.BackupSaved -> savedText
                SettingsEvent.BackupImported -> importedText
                SettingsEvent.InvalidBackup -> invalidText
                SettingsEvent.NewerBackup -> tooNewText
                SettingsEvent.Failed -> failedText
            }
            launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(text)
            }
        }
    }

    val createDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportTo(resolver, uri) }
    val openDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.readBackup(resolver, uri) }
    val pickBackupFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) viewModel.enableAutoBackup(resolver, uri) }
    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.setNotificationsGranted(NotificationPermission.isGranted(context)) }

    val healthPermission = rememberLauncherForActivityResult(viewModel.healthPermissionContract()) { granted ->
        viewModel.onHealthPermissionResult(granted)
    }

    // The permission can change in the system settings while we are away.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshHealth()
        viewModel.setNotificationsGranted(NotificationPermission.isGranted(context))
        viewModel.setRestAlarmAccess(
            RestAlarmAccess.exactAlarmsAllowed(context),
            RestAlarmAccess.backgroundRestricted(context),
        )
    }

    // The first composition does not wait for a resume.
    LaunchedEffect(viewModel) {
        viewModel.setRestAlarmAccess(
            RestAlarmAccess.exactAlarmsAllowed(context),
            RestAlarmAccess.backgroundRestricted(context),
        )
    }

    SettingsContent(
        state = state,
        updatesCard = updatesCard,
        actions = SettingsActions(
            onStepGoal = viewModel::stepGoal,
            onRemindersEnabled = viewModel::setRemindersEnabled,
            onToggleWeekday = viewModel::toggleWeekday,
            onOpenTimePicker = viewModel::openTimePicker,
            onDismissTimePicker = viewModel::dismissTimePicker,
            onSetReminderTime = viewModel::setReminderTime,
            onRestEnabled = viewModel::setRestEnabled,
            onRestSeconds = viewModel::setRestSeconds,
            onRestBeep = viewModel::setRestBeep,
            onWarmupCalculator = viewModel::setWarmupCalculator,
            onAllowNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onExport = { createDocument.launch(viewModel.suggestedFileName()) },
            onImport = { openDocument.launch(arrayOf("*/*")) },
            onConfirmImport = viewModel::confirmImport,
            onDismissImport = viewModel::dismissImport,
            onChooseLanguage = viewModel::chooseLanguage,
            onAutoBackupChange = { on ->
                if (on) pickBackupFolder.launch(null) else viewModel.disableAutoBackup()
            },
            onAutoBackupPickFolder = { pickBackupFolder.launch(null) },
            onAutoBackupNow = viewModel::backUpNow,
            onConfirmWeight = viewModel::confirmUnlikelyWeight,
            onDismissWeight = viewModel::dismissUnlikelyWeight,
            onHealthChange = { on ->
                if (on) healthPermission.launch(viewModel.healthPermissions) else viewModel.turnHealthOff()
            },
            onBodySex = viewModel::setBodySex,
            onOpenBodyField = viewModel::openBodyField,
            onConfirmBodyValue = viewModel::confirmBodyValue,
            onDismissBodyField = viewModel::dismissBodyField,
            onBodyGoalStep = viewModel::stepBodyGoal,
            onShowEnergyEstimate = viewModel::setShowEnergyEstimate,
            onTestRestAlarm = viewModel::testRestAlarm,
            onAllowExactAlarms = {
                try {
                    context.startActivity(RestAlarmAccess.exactAlarmSettingsIntent(context))
                } catch (e: ActivityNotFoundException) {
                    // No settings app: nothing to open.
                }
            },
            onOpenAppSettings = {
                try {
                    context.startActivity(RestAlarmAccess.appDetailsIntent(context))
                } catch (e: ActivityNotFoundException) {
                    // No settings app: nothing to open.
                }
            },
            onOpenBatterySettings = {
                try {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
                    )
                } catch (e: ActivityNotFoundException) {
                    // No settings app: nothing to open.
                }
            },
            onGetHealthConnect = {
                try {
                    context.startActivity(viewModel.healthInstallIntent())
                } catch (e: ActivityNotFoundException) {
                    // No store on this phone: nothing to open.
                }
            },
        ),
        snackbarHostState = snackbar,
    )
}
