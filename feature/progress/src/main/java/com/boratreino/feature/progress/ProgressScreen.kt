package com.boratreino.feature.progress

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.CardioWeek
import com.boratreino.core.model.Machine
import com.boratreino.core.model.ProgressMetric
import com.boratreino.core.ui.EmptyState
import com.boratreino.core.ui.MachineThumb
import com.boratreino.core.ui.cardioText
import com.boratreino.core.ui.formatKg
import com.boratreino.core.ui.R as CoreUiR
import com.boratreino.core.ui.theme.Numbers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** What the Progress front page can ask for. */
internal data class ProgressActions(
    val onOpenMachine: (machineId: Long) -> Unit = {},
)

/** The pages of the Progress tab. The saved choice is the enum name; an unknown or old name falls back to [OVERVIEW]. */
internal enum class ProgressPage { OVERVIEW, EXERCISES }

/** The saved page name to a page; an unknown or old name ("BODY", "STRENGTH", "HABIT") is [ProgressPage.OVERVIEW]. */
internal fun progressPageOf(name: String?): ProgressPage =
    ProgressPage.entries.firstOrNull { it.name == name } ?: ProgressPage.OVERVIEW

/**
 * The Progress tab: one fixed header (title, period pill, page tabs) above the chosen page, or, when
 * Analysis is open, the Analysis header above the detail cards. Analysis is a level inside this tab, not a
 * route, so the bottom bar stays and system back returns to Overview. The period pill is hidden on Exercises.
 */
@Composable
internal fun ProgressShell(
    onOpenMachine: (machineId: Long) -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
    statsViewModel: StatsViewModel = hiltViewModel(),
) {
    var chosen by rememberSaveable { mutableStateOf(ProgressPage.OVERVIEW.name) }
    var analysisOpen by rememberSaveable { mutableStateOf(false) }
    var anchor by rememberSaveable { mutableStateOf<String?>(null) }
    var analysisSection by rememberSaveable { mutableStateOf(AnalysisSection.MUSCLES.name) }
    val page = progressPageOf(chosen)
    val stats by statsViewModel.state.collectAsStateWithLifecycle()
    val overviewListState = rememberLazyListState()
    val analysisListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val actions = remember(statsViewModel, onOpenMachine, onOpenCalendar, scope, analysisListState) {
        StatsActions(
            onPeriod = statsViewModel::setPeriod,
            onOpenMachine = onOpenMachine,
            onAddMeasurement = statsViewModel::addMeasurement,
            onDeleteMeasurement = statsViewModel::deleteMeasurement,
            onUndoDeleteMeasurement = statsViewModel::undoDeleteMeasurement,
            onAddWeight = statsViewModel::addWeight,
            onDeleteWeight = statsViewModel::deleteWeight,
            onUndoDeleteWeight = statsViewModel::undoDeleteWeight,
            onOpenAnalysis = { card ->
                anchor = card?.name
                analysisSection = (card?.let(::sectionOf) ?: AnalysisSection.MUSCLES).name
                if (card == null) scope.launch { analysisListState.scrollToItem(0) }
                analysisOpen = true
            },
            onOpenCalendar = onOpenCalendar,
        )
    }
    BackHandler(enabled = analysisOpen) { analysisOpen = false }
    // statusBarsPadding keeps the header clear of the status bar and consumes that inset, so the pages' own Scaffolds do not add it again below it.
    Column(modifier.fillMaxSize().statusBarsPadding()) {
        if (analysisOpen) {
            AnalysisHeader(
                period = stats.period,
                onPeriod = actions.onPeriod,
                onBack = { analysisOpen = false },
            )
            AnalysisContent(
                state = stats,
                actions = actions,
                listState = analysisListState,
                anchor = AnalysisCard.entries.firstOrNull { it.name == anchor },
                onAnchorShown = { anchor = null },
                section = AnalysisSection.entries.firstOrNull { it.name == analysisSection } ?: AnalysisSection.MUSCLES,
                onSection = {
                    analysisSection = it.name
                    scope.launch { analysisListState.scrollToItem(0) }
                },
                modifier = Modifier.weight(1f),
            )
        } else {
            ProgressHeader(
                page = page,
                onPage = { chosen = it.name },
                period = stats.period,
                onPeriod = actions.onPeriod,
                showPeriod = page == ProgressPage.OVERVIEW,
            )
            when (page) {
                ProgressPage.OVERVIEW -> OverviewContent(
                    state = stats,
                    actions = actions,
                    listState = overviewListState,
                    modifier = Modifier.weight(1f),
                )
                ProgressPage.EXERCISES -> ProgressScreen(onOpenMachine = onOpenMachine, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun ProgressScreen(
    onOpenMachine: (machineId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProgressViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ProgressContent(state = state, actions = ProgressActions(onOpenMachine = onOpenMachine), modifier = modifier)
}

/** Drawn from its state alone, so screenshot tests can render it. */
@Composable
internal fun ProgressContent(
    state: ProgressUiState = ProgressUiState(),
    actions: ProgressActions = ProgressActions(),
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier, containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        when {
            !state.loaded -> Unit
            state.machines.isEmpty() -> EmptyState(
                title = stringResource(R.string.progress_empty),
                icon = CoreUiR.drawable.ic_progress,
                modifier = Modifier.padding(innerPadding),
            )
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(start = PageSidePadding, end = PageSidePadding, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "summary") { SummaryCard(state) }
                state.cardioThisWeek?.let { week ->
                    item(key = "cardio-week") { CardioWeekCard(week) }
                }
                if (state.improved.isNotEmpty()) {
                    item(key = "improved-header") { SectionTitle(stringResource(R.string.progress_most_improved)) }
                    item(key = "improved") { ImprovedCard(state.improved, actions.onOpenMachine) }
                }
                item(key = "machines-header") { SectionTitle(stringResource(R.string.progress_machines)) }
                item(key = "machines") { MachinesCard(state, actions.onOpenMachine) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = captionStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

private const val BIG_NUMBER_SIZE = 44

/** "This month": three big numbers, each with a small label. */
@Composable
private fun SummaryCard(state: ProgressUiState) {
    SectionBlock(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.progress_this_month),
                style = captionStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigNumber(state.trainingsThisMonth, stringResource(R.string.progress_stat_trainings), Modifier.weight(1f))
                BigNumber(state.recordsThisMonth, stringResource(R.string.progress_stat_records), Modifier.weight(1f))
                BigNumber(state.setsThisMonth, stringResource(R.string.progress_stat_sets), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BigNumber(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier.heightIn(min = 56.dp), horizontalAlignment = Alignment.Start) {
        Text(
            value.toString(),
            style = numberStyle(BIG_NUMBER_SIZE),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "Cardio this week: 45 min · 320 kcal". */
@Composable
private fun CardioWeekCard(week: CardioWeek) {
    SectionBlock(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.progress_cardio_week, cardioText(week.minutes, week.calories, week.distanceM)),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 8.dp),
        )
    }
}

@Composable
private fun ImprovedCard(rows: List<ImprovedRow>, onOpen: (Long) -> Unit) {
    SectionBlock(Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val from = formatKg(row.improvement.from)
            val to = formatKg(row.improvement.to)
            val detail = when (row.metric) {
                ProgressMetric.WEIGHT, ProgressMetric.ONE_RM -> stringResource(R.string.progress_from_to_kg, from, to)
                ProgressMetric.REPS -> stringResource(R.string.progress_from_to_reps, from, to)
                ProgressMetric.MINUTES -> stringResource(R.string.progress_from_to_minutes, from, to)
                ProgressMetric.SPEED -> stringResource(R.string.progress_from_to_speed, formatSpeed(row.improvement.from), formatSpeed(row.improvement.to))
                ProgressMetric.INTENSITY -> stringResource(R.string.progress_from_to_intensity, formatIntensity(row.improvement.from), formatIntensity(row.improvement.to))
                ProgressMetric.DISTANCE -> stringResource(R.string.progress_from_to_distance, formatKm(row.improvement.from), formatKm(row.improvement.to))
                ProgressMetric.SECONDS -> stringResource(R.string.progress_from_to_seconds, from, to)
                ProgressMetric.METRES -> stringResource(R.string.progress_from_to_metres, from, to)
            }
            ExerciseRow(
                machine = row.machine,
                detail = detail,
                metric = row.metric,
                trend = row.trend,
                changePercent = row.improvement.percent,
                onClick = { onOpen(row.machine.id) },
            )
        }
    }
}

/** The Exercises list: one card, one row per exercise. */
@Composable
private fun MachinesCard(state: ProgressUiState, onOpen: (Long) -> Unit) {
    SectionBlock(Modifier.fillMaxWidth()) {
        state.machines.forEachIndexed { index, row ->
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
