package com.boratreino.feature.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.BodyInsightRules
import com.boratreino.core.model.MeasurementRules
import com.boratreino.core.model.MeasurementSanityRules
import com.boratreino.core.model.MuscleRecency
import com.boratreino.core.model.Record
import com.boratreino.core.model.RepRange
import com.boratreino.core.model.StatsPeriod
import com.boratreino.core.model.StatsReport
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.formatKg
import com.boratreino.core.ui.label
import java.time.LocalDate

private const val RECENT_DAYS = 3
private const val WEEK_DAYS = 7
private const val MAX_RECORDS = 10

/** One entry of the Analysis list. The key is the LazyColumn item key, so an anchor maps to an index by key. */
private sealed interface AnalysisItem {
    val key: String

    data object Empty : AnalysisItem {
        override val key = "empty"
    }

    data class CardItem(val card: AnalysisCard) : AnalysisItem {
        override val key: String = card.name
    }
}

/** Whether [card] has anything to show for [state] (the card's own condition from the old pages). */
private fun isPresent(card: AnalysisCard, state: StatsUiState, report: StatsReport): Boolean = when (card) {
    AnalysisCard.TREND -> report.machineTrends.isNotEmpty()
    AnalysisCard.WORKLOAD -> report.workload != null
    AnalysisCard.PATTERNS -> report.patterns != null
    AnalysisCard.BALANCE -> hasBalance(report.balance)
    AnalysisCard.RECORDS -> report.records.isNotEmpty()
    AnalysisCard.MUSCLE_SETS -> true
    AnalysisCard.BODY_MAP, AnalysisCard.MUSCLES -> BodyInsightRules.muscleDetailLoad(report).values.any { it > 0 }
    AnalysisCard.REP_RANGES -> report.repRanges.any { it.sets > 0 }
    AnalysisCard.WEEKLY_VOLUME -> report.muscleWeeks.any { it.volumeKg > 0 }
    AnalysisCard.STRENGTH_VS_WEIGHT -> hasStrengthChart(report)
    AnalysisCard.RELATIVE_STRENGTH -> hasRelativeStrength(state)
    AnalysisCard.ENERGY -> state.energy?.points?.isNotEmpty() == true
    AnalysisCard.CARDIO -> report.cardioBlocks.isNotEmpty()
    AnalysisCard.RECENCY -> true
    AnalysisCard.MEASUREMENTS -> true
    AnalysisCard.PROPORTIONS -> report.waistHip.isNotEmpty()
    AnalysisCard.BODY_COMPOSITION -> hasBodyComposition(state)
}

/** Every card in display order (section by section, then the card order within each section). */
private val AllCardsInOrder: List<AnalysisCard> = listOf(
    AnalysisCard.MUSCLE_SETS, AnalysisCard.BODY_MAP, AnalysisCard.MUSCLES, AnalysisCard.RECENCY,
    AnalysisCard.WEEKLY_VOLUME,
    AnalysisCard.RECORDS, AnalysisCard.REP_RANGES, AnalysisCard.STRENGTH_VS_WEIGHT, AnalysisCard.RELATIVE_STRENGTH,
    AnalysisCard.ENERGY, AnalysisCard.CARDIO,
    AnalysisCard.MEASUREMENTS, AnalysisCard.PROPORTIONS, AnalysisCard.BODY_COMPOSITION,
    AnalysisCard.TREND, AnalysisCard.WORKLOAD, AnalysisCard.PATTERNS, AnalysisCard.BALANCE,
)

/** The present cards in display order; the empty period shows only the measurements. Empty when there is no report. */
private fun presentCards(state: StatsUiState): List<AnalysisCard> {
    val report = state.report ?: return emptyList()
    if (report.isEmptyPeriod()) return listOf(AnalysisCard.MEASUREMENTS)
    return AllCardsInOrder.filter { isPresent(it, state, report) }
}

/** Pure: every present card for this state, in display order. */
internal fun analysisCards(state: StatsUiState): List<AnalysisCard> = presentCards(state)

/** Pure: the present cards of [section], in display order. */
internal fun analysisCards(state: StatsUiState, section: AnalysisSection): List<AnalysisCard> =
    presentCards(state).filter { sectionOf(it) == section }

/** Pure: the sections having a present card, in enum order. Empty with no report; the empty period has only BODY. */
internal fun analysisSections(state: StatsUiState): List<AnalysisSection> {
    val present = presentCards(state).map { sectionOf(it) }.toSet()
    return AnalysisSection.entries.filter { it in present }
}

/** The list items of the selected [section]: the empty-period card first when the period is empty. */
private fun analysisItems(state: StatsUiState, section: AnalysisSection?): List<AnalysisItem> {
    val report = state.report ?: return emptyList()
    val cards = section?.let { analysisCards(state, it) }.orEmpty().map { AnalysisItem.CardItem(it) }
    return if (report.isEmptyPeriod()) listOf(AnalysisItem.Empty) + cards else cards
}

@Composable
private fun sectionLabel(section: AnalysisSection): String = stringResource(
    when (section) {
        AnalysisSection.MUSCLES -> R.string.analysis_group_muscles
        AnalysisSection.STRENGTH -> R.string.stats_page_strength
        AnalysisSection.HABIT -> R.string.stats_page_habit
        AnalysisSection.BODY -> R.string.stats_page_body
        AnalysisSection.HIGHLIGHTS -> R.string.analysis_section_highlights
    },
)

/** The scrollable row of section chips at the top of Analysis. */
@Composable
private fun SectionChips(sections: List<AnalysisSection>, selected: AnalysisSection?, onSection: (AnalysisSection) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (section in sections) {
            BoraChip(label = sectionLabel(section), selected = section == selected, onClick = { onSection(section) })
        }
    }
}

/**
 * The Analysis level: the existing detail cards (the header lives in [ProgressShell]). Drawn from its state
 * alone. Scrolls to [anchor] once it is present, then calls [onAnchorShown].
 */
@Composable
internal fun AnalysisContent(
    state: StatsUiState,
    actions: StatsActions,
    listState: LazyListState,
    anchor: AnalysisCard?,
    onAnchorShown: () -> Unit,
    section: AnalysisSection,
    onSection: (AnalysisSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val report = state.report
    var measureType by rememberSaveable { mutableStateOf<String?>(null) }
    var logSheetOpen by rememberSaveable { mutableStateOf(false) }
    var unlikely by remember { mutableStateOf<UnlikelyMeasurement?>(null) }
    var unlikelyWeight by remember { mutableStateOf<UnlikelyWeight?>(null) }
    val selectedMeasure = MeasureChoice.fromKey(measureType)
    val sections = analysisSections(state)
    val shown = if (section in sections) section else sections.firstOrNull()
    val entries = analysisItems(state, shown)
    // Index 0 is the chip row.
    val anchorIndex = if (anchor == null) -1 else entries.indexOfFirst { it.key == anchor.name }.let { if (it < 0) it else it + 1 }
    LaunchedEffect(anchor, anchorIndex, state.loaded) {
        if (anchor == null) return@LaunchedEffect
        if (anchorIndex >= 0) {
            listState.scrollToItem(anchorIndex)
            onAnchorShown()
        } else if (state.loaded && report != null) {
            onAnchorShown()
        }
    }
    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = PageSidePadding, end = PageSidePadding, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (report == null) return@LazyColumn
        if (sections.isNotEmpty()) {
            item(key = "sections") { SectionChips(sections, shown, onSection) }
        }
        items(entries, key = { it.key }) { item ->
            when (item) {
                AnalysisItem.Empty -> StatsEmptyCard()
                is AnalysisItem.CardItem -> when (item.card) {
                    AnalysisCard.TREND -> TrendSummaryCard(report.machineTrends, actions.onOpenMachine)
                    AnalysisCard.WORKLOAD -> report.workload?.let { WorkloadCard(it) }
                    AnalysisCard.PATTERNS -> report.patterns?.let { PatternsCard(it) }
                    AnalysisCard.BALANCE -> BalanceCard(report.balance)
                    AnalysisCard.RECORDS -> RecordsCard(report, actions.onOpenMachine)
                    AnalysisCard.MUSCLE_SETS -> MuscleSetsCard(
                        report = report,
                        machineNames = state.machineNames,
                        expandable = true,
                        onOpenMachine = actions.onOpenMachine,
                    )
                    AnalysisCard.BODY_MAP -> BodyMapCard(report)
                    AnalysisCard.MUSCLES -> MusclesCard(report)
                    AnalysisCard.REP_RANGES -> RepRangesCard(report)
                    AnalysisCard.WEEKLY_VOLUME -> WeeklyVolumeCard(report)
                    AnalysisCard.STRENGTH_VS_WEIGHT -> StrengthVsWeightCard(state)
                    AnalysisCard.RELATIVE_STRENGTH -> RelativeStrengthCard(state)
                    AnalysisCard.ENERGY -> state.energy?.let { EnergyCard(it) }
                    AnalysisCard.CARDIO -> CardioCard(report)
                    AnalysisCard.RECENCY -> RecencyCard(report)
                    AnalysisCard.MEASUREMENTS -> MeasurementsCard(
                        measurements = state.measurements,
                        from = report.from,
                        today = report.to,
                        selected = selectedMeasure,
                        onSelect = { measureType = it.key },
                        onLog = { logSheetOpen = true },
                        onDelete = { actions.onDeleteMeasurement(it.id) },
                        onUndo = actions.onUndoDeleteMeasurement,
                        weights = state.weights,
                        onDeleteWeight = { actions.onDeleteWeight(it.date) },
                        onUndoWeight = actions.onUndoDeleteWeight,
                    )
                    AnalysisCard.PROPORTIONS -> ProportionsCard(report.waistHip, report.to)
                    AnalysisCard.BODY_COMPOSITION -> BodyCompositionCard(state, report.to)
                }
            }
        }
    }
    unlikely?.let { pending ->
        UnlikelyMeasurementDialog(
            pending = pending,
            onSave = {
                actions.onAddMeasurement(LocalDate.now(), pending.type, pending.valueCm)
                measureType = MeasureChoice.Tape(pending.type).key
                logSheetOpen = false
                unlikely = null
            },
            onCancel = { unlikely = null },
        )
    }
    unlikelyWeight?.let { pending ->
        UnlikelyWeightDialog(
            pending = pending,
            onSave = {
                actions.onAddWeight(pending.kg)
                measureType = MeasureChoice.Weight.key
                logSheetOpen = false
                unlikelyWeight = null
            },
            onCancel = { unlikelyWeight = null },
        )
    }
    if (logSheetOpen) {
        LogMeasurementSheet(
            measurements = state.measurements,
            initialChoice = selectedMeasure ?: defaultMeasureChoice(state.weights, state.measurements),
            weights = state.weights,
            profileWeightKg = state.profile?.weightKg,
            onSave = { choice, value ->
                when (choice) {
                    MeasureChoice.Weight -> {
                        val previous = previousWeightKg(state.weights, LocalDate.now())
                        if (MeasurementSanityRules.isUnlikelyWeight(value, previous)) {
                            unlikelyWeight = UnlikelyWeight(value, previous)
                        } else {
                            actions.onAddWeight(value)
                            measureType = choice.key
                            logSheetOpen = false
                        }
                    }
                    is MeasureChoice.Tape -> {
                        val previous = MeasurementRules.latest(state.measurements, choice.type)?.valueCm
                        if (MeasurementSanityRules.isUnlikely(choice.type, value, previous)) {
                            unlikely = UnlikelyMeasurement(choice.type, value, previous)
                        } else {
                            actions.onAddMeasurement(LocalDate.now(), choice.type, value)
                            measureType = choice.key
                            logSheetOpen = false
                        }
                    }
                }
            },
            onDismiss = { logSheetOpen = false },
        )
    }
}

@Composable
internal fun periodLabel(period: StatsPeriod): String = stringResource(
    when (period) {
        StatsPeriod.ONE_WEEK -> R.string.stats_period_1w
        StatsPeriod.FOUR_WEEKS -> R.string.stats_period_4w
        StatsPeriod.THREE_MONTHS -> R.string.progress_range_3m
        StatsPeriod.ONE_YEAR -> R.string.progress_range_1y
        StatsPeriod.ALL -> R.string.progress_range_all
    },
)

@Composable
internal fun StatsCard(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SectionBlock(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = captionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
internal fun StatsEmptyCard(modifier: Modifier = Modifier) {
    SectionBlock(modifier = modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.stats_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        )
    }
}

/** Stacked weekly volume by muscle group, with its legend. */
@Composable
internal fun WeeklyVolumeCard(report: StatsReport, modifier: Modifier = Modifier) {
    StatsCard(stringResource(R.string.stats_volume_title), modifier) {
        StackedWeekBars(report.weeks, report.muscleWeeks)
        MuscleLegend(report.muscleWeeks)
    }
}

/** One row per muscle group with a dot for how long ago it was trained. */
@Composable
internal fun RecencyCard(report: StatsReport, modifier: Modifier = Modifier) {
    StatsCard(stringResource(R.string.stats_recency_title), modifier) {
        Column {
            report.recency.forEach { RecencyRow(it) }
        }
    }
}

@Composable
private fun RecencyRow(item: MuscleRecency) {
    val colors = MaterialTheme.colorScheme
    val days = item.daysSince
    val dot = when {
        days == null -> colors.outline
        days <= RECENT_DAYS -> colors.primary
        days <= WEEK_DAYS -> StatsPalette.amber()
        else -> colors.onSurfaceVariant.copy(alpha = 0.5f)
    }
    val text = when (days) {
        null -> stringResource(R.string.stats_never)
        0 -> stringResource(R.string.stats_today)
        else -> pluralStringResource(R.plurals.stats_days_ago, days, days)
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Canvas(Modifier.size(12.dp)) {
            if (days == null) {
                val stroke = 1.5.dp.toPx()
                drawCircle(dot, radius = (size.minDimension - stroke) / 2f, style = Stroke(stroke))
            } else {
                drawCircle(dot)
            }
        }
        Text(item.muscleGroup.label(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

/** The last records, newest first. */
@Composable
internal fun RecordsCard(report: StatsReport, onOpenMachine: (Long) -> Unit, modifier: Modifier = Modifier) {
    StatsCard(stringResource(R.string.stats_records_title), modifier) {
        Column {
            report.records.take(MAX_RECORDS).forEachIndexed { index, event ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val text = when (val record = event.record) {
                    is Record.HeaviestWeight -> stringResource(R.string.stats_record_heaviest, formatKg(record.weightKg))
                    is Record.MostReps -> stringResource(R.string.stats_record_most_reps, record.reps, formatKg(record.weightKg))
                    is Record.LongestTime ->
                        if (record.weightKg > 0.0) {
                            stringResource(R.string.stats_record_longest_time, record.seconds, formatKg(record.weightKg))
                        } else {
                            stringResource(R.string.stats_record_longest_time_no_load, record.seconds)
                        }
                    is Record.LongestDistance ->
                        if (record.weightKg > 0.0) {
                            stringResource(R.string.stats_record_longest_distance, record.distanceM, formatKg(record.weightKg))
                        } else {
                            stringResource(R.string.stats_record_longest_distance_no_load, record.distanceM)
                        }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMachine(event.machine.id) }
                        .heightIn(min = 56.dp)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            event.machine.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        formatShortDate(event.date, report.to),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** One stacked bar of the share of sets in each rep range. */
@Composable
internal fun RepRangesCard(report: StatsReport, modifier: Modifier = Modifier) {
    val colors = StatsPalette.rangeColors()
    val shares = report.repRanges.map { share ->
        val index = share.range.ordinal
        ShareValue(
            label = repRangeLabel(share.range),
            percent = share.percent,
            percentLabel = stringResource(R.string.stats_percent_plain, formatDecimal(share.percent, 0)),
            color = colors[index],
        )
    }
    StatsCard(stringResource(R.string.stats_rep_ranges_title), modifier) {
        StackedShareBar(shares)
    }
}

@Composable
private fun repRangeLabel(range: RepRange): String = stringResource(
    when (range) {
        RepRange.R1_5 -> R.string.stats_reps_1_5
        RepRange.R6_8 -> R.string.stats_reps_6_8
        RepRange.R9_12 -> R.string.stats_reps_9_12
        RepRange.R13_PLUS -> R.string.stats_reps_13_plus
    },
)
