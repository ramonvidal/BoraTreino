package com.boratreino.feature.progress

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.CardioWeek
import com.boratreino.core.model.ProgressMetric
import com.boratreino.core.model.ProgressRange
import com.boratreino.core.model.SessionPoint
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.EmptyState
import com.boratreino.core.ui.cardioText
import com.boratreino.core.ui.formatKg
import com.boratreino.core.ui.R as CoreUiR
import java.time.LocalDate
import kotlin.math.roundToInt

/** Sessions listed before "Show all". */
internal const val SESSIONS_SHOWN = 5

/** What the machine detail can ask for. */
internal data class MachineProgressActions(
    val onBack: () -> Unit = {},
    val onSelectRange: (ProgressRange) -> Unit = {},
    val onSelectPoint: (index: Int?) -> Unit = {},
    val onShowAll: () -> Unit = {},
    val onShowOneRm: (Boolean) -> Unit = {},
    val onCardioMetric: (ProgressMetric) -> Unit = {},
)

private const val TITLE_SIZE = 28
private const val STAT_NUMBER_SIZE = 44

@Composable
internal fun MachineProgressScreen(
    onBack: () -> Unit,
    viewModel: MachineProgressViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MachineProgressContent(
        state = state,
        actions = MachineProgressActions(
            onBack = onBack,
            onSelectRange = viewModel::selectRange,
            onSelectPoint = viewModel::selectPoint,
            onShowAll = viewModel::showAllSessions,
            onShowOneRm = viewModel::setShowOneRm,
            onCardioMetric = viewModel::setCardioMetric,
        ),
    )
}

/** Drawn from its state alone, so screenshot tests can render it. */
@Composable
internal fun MachineProgressContent(
    state: MachineProgressUiState = MachineProgressUiState(),
    actions: MachineProgressActions = MachineProgressActions(),
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(state.name, style = numberStyle(TITLE_SIZE), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(painterResource(CoreUiR.drawable.ic_back), stringResource(CoreUiR.string.back))
                    }
                },
            )
        },
    ) { innerPadding ->
        when {
            !state.loaded -> Unit
            !state.found -> EmptyState(
                title = stringResource(R.string.progress_machine_not_found),
                modifier = Modifier.padding(innerPadding),
            )
            else -> DetailList(state, actions, Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun DetailList(state: MachineProgressUiState, actions: MachineProgressActions, modifier: Modifier) {
    val newestFirst = state.points.asReversed()
    val visible = if (state.showAll) newestFirst else newestFirst.take(SESSIONS_SHOWN)
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = PageSidePadding, end = PageSidePadding, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "tiles") { Tiles(state) }
        item(key = "ranges") { RangeChips(state.range, actions.onSelectRange) }
        if (state.oneRmAvailable) {
            item(key = "view") { ViewChips(state.showOneRm, actions.onShowOneRm) }
        }
        if (state.cardioMetrics.size > 1) {
            item(key = "cardio-metrics") { CardioMetricChips(state.cardioMetrics, state.metric, actions.onCardioMetric) }
        }
        if (state.measureMetrics.size > 1) {
            item(key = "measure-metrics") { CardioMetricChips(state.measureMetrics, state.metric, actions.onCardioMetric) }
        }
        item(key = "chart") { ChartCard(state, actions.onSelectPoint) }
        if (state.trend != null) {
            item(key = "trend") {
                TrendCard(
                    result = state.trend,
                    forecast = state.forecast,
                    valueFormatter = ::formatEstimate1,
                    unit = trendUnit(state.trendMetric),
                    exploratory = state.trendMetric == ProgressMetric.ONE_RM,
                )
            }
        }
        if (state.cardioRecords.isNotEmpty()) {
            item(key = "cardio-records") { CardioRecordsCard(state.cardioRecords) }
        }
        if (state.oneRmAvailable && state.oneRmBest != null) {
            item(key = "one-rm-best") { OneRmBestCard(state.oneRmBest, state.today) }
        }
        if (state.weeks.isNotEmpty()) {
            item(key = "weeks") { WeeksCard(state.weeks, state.today) }
        }
        if (state.points.isNotEmpty()) {
            item(key = "sessions-header") {
                Text(
                    stringResource(R.string.progress_sessions),
                    style = captionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "sessions") { SessionsCard(state, visible) }
            if (!state.showAll && newestFirst.size > SESSIONS_SHOWN) {
                item(key = "show-all") {
                    TextButton(onClick = actions.onShowAll, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.progress_show_all_count, newestFirst.size))
                    }
                }
            }
        }
    }
}

@Composable
private fun Tiles(state: MachineProgressUiState) {
    val best = state.best
    val change = state.change
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatTile(
            label = stringResource(
                if (state.metric == ProgressMetric.ONE_RM) R.string.progress_tile_best_one_rm else R.string.progress_tile_best,
            ),
            value = if (best == null) stringResource(R.string.progress_dash) else valueText(state.metric, best.value),
            hint = best?.let { formatFullDate(it.date) },
            modifier = Modifier.weight(1f),
            valueColor = MaterialTheme.colorScheme.primary,
        )
        StatTile(
            label = stringResource(R.string.progress_tile_change),
            value = when {
                change == null -> stringResource(R.string.progress_dash)
                change == 0.0 -> stringResource(R.string.progress_no_change)
                else -> deltaText(state.metric, change)
            },
            hint = if (change == null) stringResource(R.string.progress_change_needs_two) else null,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    hint: String?,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 64.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = captionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = numberStyle(STAT_NUMBER_SIZE), color = valueColor)
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RangeChips(selected: ProgressRange, onSelect: (ProgressRange) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (range in ProgressRange.entries) {
            BoraChip(
                label = rangeLabel(range),
                selected = range == selected,
                onClick = { onSelect(range) },
            )
        }
    }
}

/** Top weight | Est. 1RM: which value the chart follows. */
@Composable
private fun ViewChips(showOneRm: Boolean, onShowOneRm: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (oneRm in listOf(false, true)) {
            BoraChip(
                label = stringResource(if (oneRm) R.string.progress_view_one_rm else R.string.progress_view_top_weight),
                selected = showOneRm == oneRm,
                onClick = { onShowOneRm(oneRm) },
            )
        }
    }
}

/** Speed | Intensity | Distance | Time (those with data): which cardio measure the chart and the sessions follow. */
@Composable
private fun CardioMetricChips(metrics: List<ProgressMetric>, selected: ProgressMetric, onSelect: (ProgressMetric) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (metric in metrics) {
            BoraChip(
                label = cardioMetricName(metric),
                selected = metric == selected,
                onClick = { onSelect(metric) },
            )
        }
    }
}

/** The chip label of a metric: "Speed", "Intensity", "Distance" or "Time", and "Weight" for the strength chip row. */
@Composable
internal fun cardioMetricName(metric: ProgressMetric): String = stringResource(
    when (metric) {
        ProgressMetric.SPEED -> R.string.progress_metric_speed
        ProgressMetric.INTENSITY -> R.string.progress_metric_intensity
        ProgressMetric.DISTANCE, ProgressMetric.METRES -> R.string.progress_metric_distance
        ProgressMetric.WEIGHT -> R.string.progress_metric_weight
        else -> R.string.progress_metric_time
    },
)

/** The all-time bests of a cardio exercise, one neutral line each: best speed, highest intensity, longest distance, longest time. */
@Composable
private fun CardioRecordsCard(records: List<CardioRecord>) {
    SectionBlock(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.stats_records_title), style = captionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            for (record in records) {
                val value = valueText(record.metric, record.point.value)
                val label = stringResource(
                    when (record.metric) {
                        ProgressMetric.SPEED -> R.string.progress_record_speed
                        ProgressMetric.INTENSITY -> R.string.progress_record_intensity
                        ProgressMetric.DISTANCE -> R.string.progress_record_distance
                        else -> R.string.progress_record_time
                    },
                    value,
                )
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.heightIn(min = 28.dp))
            }
        }
    }
}

/** "Best estimated 1RM": the value, its date and the set it came from. */
@Composable
private fun OneRmBestCard(best: SessionPoint, today: LocalDate) {
    SectionBlock(Modifier.fillMaxWidth()) {
        StatTile(
            label = stringResource(R.string.progress_one_rm_card_title),
            value = valueText(ProgressMetric.ONE_RM, best.value),
            hint = stringResource(R.string.progress_detail_pair, formatShortDate(best.date, today), setOnlyText(best)),
            valueColor = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun rangeLabel(range: ProgressRange): String = stringResource(
    when (range) {
        ProgressRange.THREE_MONTHS -> R.string.progress_range_3m
        ProgressRange.ONE_YEAR -> R.string.progress_range_1y
        ProgressRange.ALL -> R.string.progress_range_all
    },
)

@Composable
private fun ChartCard(state: MachineProgressUiState, onSelect: (Int?) -> Unit) {
    val points = state.points
    val title = when (state.metric) {
        ProgressMetric.WEIGHT -> stringResource(R.string.progress_chart_title_weight)
        ProgressMetric.REPS -> stringResource(R.string.progress_chart_title_reps)
        ProgressMetric.MINUTES -> stringResource(R.string.progress_chart_title_minutes)
        ProgressMetric.ONE_RM -> stringResource(R.string.progress_chart_title_one_rm)
        ProgressMetric.SPEED -> stringResource(R.string.progress_chart_title_speed)
        ProgressMetric.INTENSITY -> stringResource(R.string.progress_chart_title_intensity)
        ProgressMetric.DISTANCE -> stringResource(R.string.progress_chart_title_distance)
        ProgressMetric.SECONDS -> stringResource(R.string.progress_chart_title_seconds)
        ProgressMetric.METRES -> stringResource(R.string.progress_chart_title_metres)
    }
    SectionBlock(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = captionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (points.isEmpty()) {
                Box(Modifier.fillMaxWidth().heightIn(min = 96.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.progress_chart_not_enough),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val selected = state.selectedIndex?.let { points.getOrNull(it) }
                val tooltip = selected?.let {
                    stringResource(
                        R.string.progress_detail,
                        formatFullDate(it.date),
                        topText(state.metric, it),
                        setsText(it),
                    )
                }
                ProgressChart(
                    points = points,
                    scale = state.scale,
                    axisStart = state.axisStart,
                    axisEnd = state.axisEnd,
                    selectedIndex = state.selectedIndex,
                    onSelect = onSelect,
                    tooltip = tooltip,
                    description = chartDescription(state),
                    valueFormat = valueFormatter(state.metric),
                )
                if (state.metric == ProgressMetric.ONE_RM) {
                    Text(
                        stringResource(R.string.progress_one_rm_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Plain number formatting for chart labels: estimates keep one decimal, other values up to two. */
private fun valueFormatter(metric: ProgressMetric): (Double) -> String = when (metric) {
    ProgressMetric.INTENSITY -> { value -> formatIntensity(value) }
    ProgressMetric.ONE_RM, ProgressMetric.SPEED, ProgressMetric.DISTANCE -> ::formatEstimate1
    ProgressMetric.SECONDS, ProgressMetric.METRES -> ::formatWhole
    else -> ::formatKg1
}

/** Whole numbers for the time and distance axes. */
private fun formatWhole(value: Double): String = value.roundToInt().toString()

private fun formatEstimate1(value: Double): String = formatEstimate(value)

private fun formatKg1(value: Double): String = formatKg(value)

/** "Top weight from 100 kg on 3 Sep to 125 kg on 2 Nov; best 125 kg". */
@Composable
private fun chartDescription(state: MachineProgressUiState): String {
    val points = state.points
    val first = points.first()
    val last = points.last()
    val best = points.maxOf { it.value }
    val metric = state.metric
    val number = valueFormatter(metric)
    if (metric.isCardioValue() || metric == ProgressMetric.SECONDS || metric == ProgressMetric.METRES) {
        val name = cardioMetricName(metric)
        return if (points.size < 2) {
            stringResource(
                R.string.progress_chart_description_one_cardio,
                name,
                valueText(metric, last.value),
                formatShortDate(last.date, state.today),
            )
        } else {
            stringResource(
                R.string.progress_chart_description_cardio,
                name,
                valueText(metric, first.value),
                formatShortDate(first.date, state.today),
                valueText(metric, last.value),
                formatShortDate(last.date, state.today),
                valueText(metric, best),
            )
        }
    }
    return if (points.size < 2) {
        stringResource(
            when (metric) {
                ProgressMetric.WEIGHT -> R.string.progress_chart_description_one_weight
                ProgressMetric.REPS -> R.string.progress_chart_description_one_reps
                ProgressMetric.MINUTES -> R.string.progress_chart_description_one_minutes
                ProgressMetric.ONE_RM -> R.string.progress_chart_description_one_one_rm
                else -> R.string.progress_chart_description_one_minutes
            },
            number(last.value),
            formatShortDate(last.date, state.today),
        )
    } else {
        stringResource(
            when (metric) {
                ProgressMetric.WEIGHT -> R.string.progress_chart_description_weight
                ProgressMetric.REPS -> R.string.progress_chart_description_reps
                ProgressMetric.MINUTES -> R.string.progress_chart_description_minutes
                ProgressMetric.ONE_RM -> R.string.progress_chart_description_one_rm
                else -> R.string.progress_chart_description_minutes
            },
            number(first.value),
            formatShortDate(first.date, state.today),
            number(last.value),
            formatShortDate(last.date, state.today),
            number(best),
        )
    }
}

/** The shown sessions as one card, rows separated by dividers. */
@Composable
private fun SessionsCard(state: MachineProgressUiState, points: List<SessionPoint>) {
    SectionBlock(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            points.forEachIndexed { index, point ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    stringResource(
                        R.string.progress_detail,
                        formatShortDate(point.date, state.today),
                        topText(state.metric, point),
                        setsText(point),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 8.dp),
                )
            }
        }
    }
}

/** "Minutes per week": 12 bars, then a row per week that had cardio, newest first. */
@Composable
private fun WeeksCard(weeks: List<CardioWeek>, today: LocalDate) {
    val currentStart = weeks.last().weekStart
    SectionBlock(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.progress_weeks_title), style = captionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            WeeklyBars(weeks, description = weeksDescription(weeks))
            for (week in weeks.asReversed()) {
                if (week.minutes == 0 && week.calories == 0 && week.distanceM == 0) continue
                val label = if (week.weekStart == currentStart) {
                    stringResource(R.string.progress_week_this)
                } else {
                    stringResource(R.string.progress_week_of, formatShortDate(week.weekStart, today))
                }
                Text(
                    stringResource(R.string.progress_detail_pair, label, cardioText(week.minutes, week.calories, week.distanceM)),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun weeksDescription(weeks: List<CardioWeek>): String {
    val total = weeks.sumOf { it.minutes }
    val best = weeks.maxOf { it.minutes }
    return stringResource(R.string.progress_weeks_description, weeks.size, total, best)
}
