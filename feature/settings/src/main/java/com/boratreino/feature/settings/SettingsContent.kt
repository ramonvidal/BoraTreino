package com.boratreino.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import com.boratreino.core.ui.R as CoreUiR

/** The sub-pages of Settings; the main screen is a list of rows that open them. */
internal enum class SettingsPage { TRAINING, BODY, DATA, APP }

/** Drawn from its state alone, so screenshot tests can render it. */
@Composable
internal fun SettingsContent(
    state: SettingsUiState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    updatesCard: (@Composable () -> Unit)? = null,
    initialPage: SettingsPage? = null,
) {
    var page by rememberSaveable { mutableStateOf(initialPage) }
    BackHandler(enabled = page != null) { page = null }
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            val open = page
            SettingsHeader(
                title = stringResource(if (open == null) R.string.settings_title else open.titleRes()),
                onBack = if (open != null) ({ page = null }) else null,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (!state.loaded) {
            Column(Modifier.fillMaxSize().padding(innerPadding)) {}
        } else {
            SettingsPageList(
                page = page,
                state = state,
                actions = actions,
                updatesCard = updatesCard,
                onOpen = { page = it },
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            )
        }
    }

    SettingsDialogsHost(state, actions)
}

@Composable
private fun SettingsDialogsHost(state: SettingsUiState, actions: SettingsActions) {
    if (state.timePickerOpen) TimeDialog(state, actions)
    if (state.body.dialog != null) BodyDialog(state.body, state.body.dialog, actions)
    if (state.importConfirm != null) ImportDialog(state.importConfirm, actions)
    if (state.weightConfirm != null) WeightConfirmDialog(state.weightConfirm, actions)
}

/** The rows of the main list, or the sections of the open [page]. */
@Composable
private fun SettingsPageList(
    page: SettingsPage?,
    state: SettingsUiState,
    actions: SettingsActions,
    updatesCard: (@Composable () -> Unit)?,
    onOpen: (SettingsPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (page) {
            null -> {
                SettingsPage.entries.forEach { entry ->
                    item(key = entry.name) {
                        PageRow(
                            title = stringResource(entry.titleRes()),
                            summary = entry.summary(state),
                            onClick = { onOpen(entry) },
                        )
                    }
                }
            }
            SettingsPage.TRAINING -> {
                if (state.showNotificationsSection) item { NotificationsSection(actions) }
                item { GoalSection(state, actions) }
                item { RemindersSection(state, actions) }
                item { RestTimerSection(state, actions) }
                item { WarmupSection(state, actions) }
            }
            SettingsPage.BODY -> item { BodySection(state.body, actions) }
            SettingsPage.DATA -> {
                item { BackupSection(actions) }
                item { AutoBackupSection(state.autoBackup, actions) }
                if (state.health != HealthCardState.Hidden) item { HealthSection(state.health, actions) }
            }
            SettingsPage.APP -> {
                if (updatesCard != null) item { updatesCard() }
                item { LanguageSection(state, actions) }
                item { AboutSection(state) }
            }
        }
    }
}

/** The big title in the Numbers font; sub-pages add a back button before it. */
@Composable
private fun SettingsHeader(title: String, onBack: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack != null) 12.dp else 24.dp, end = 24.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    painterResource(CoreUiR.drawable.ic_back),
                    contentDescription = stringResource(CoreUiR.string.back),
                )
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            fontFamily = Numbers,
            fontWeight = FontWeight.Bold,
            fontSize = if (onBack == null) 48.sp else 36.sp,
            lineHeight = if (onBack == null) 50.sp else 40.sp,
            letterSpacing = (-0.03).em,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

private fun SettingsPage.titleRes(): Int = when (this) {
    SettingsPage.TRAINING -> R.string.settings_section_training
    SettingsPage.BODY -> R.string.settings_body_title
    SettingsPage.DATA -> R.string.settings_section_data
    SettingsPage.APP -> R.string.settings_section_app
}

/** The muted line under a row's title: what the page currently holds. */
@Composable
private fun SettingsPage.summary(state: SettingsUiState): String = when (this) {
    SettingsPage.TRAINING -> stringResource(
        R.string.settings_training_summary,
        pluralStringResource(R.plurals.settings_summary_goal, state.weeklyGoal, state.weeklyGoal),
        if (state.restTimer.enabled) {
            stringResource(R.string.settings_summary_rest, state.restTimer.defaultSeconds)
        } else {
            stringResource(R.string.settings_summary_rest_off)
        },
    )
    SettingsPage.BODY -> {
        val weight = state.body.draft.weightKg
        val height = state.body.draft.heightCm
        if (weight == null || height == null) {
            stringResource(R.string.settings_body_not_set)
        } else {
            stringResource(R.string.settings_body_summary, weight.plain(), height)
        }
    }
    SettingsPage.DATA -> stringResource(R.string.settings_data_summary)
    SettingsPage.APP -> stringResource(R.string.settings_app_summary, state.language.label, state.installedVersion)
}

/** One row of the main list: title, current value, chevron, a divider under it. */
@Composable
private fun PageRow(title: String, summary: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painterResource(CoreUiR.drawable.ic_expand_more),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(-90f),
            )
        }
        HorizontalDivider(color = Monolito.Line)
    }
}
