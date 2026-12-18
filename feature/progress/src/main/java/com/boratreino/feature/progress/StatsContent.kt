package com.boratreino.feature.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.Record
import com.boratreino.core.model.RepRange
import com.boratreino.core.model.StatsPeriod
import com.boratreino.core.model.StatsReport
import com.boratreino.core.ui.formatKg

private const val MAX_RECORDS = 10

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
