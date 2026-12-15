package com.boratreino.feature.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.MachineTrend
import com.boratreino.core.model.TrendVerdict

/** Names listed per verdict group before "and N more". */
internal const val TREND_NAMES_SHOWN = 3

/** The verdict groups in display order. */
private val TREND_ORDER = listOf(
    TrendVerdict.RISING,
    TrendVerdict.PLATEAU,
    TrendVerdict.FALLING,
    TrendVerdict.NOT_ENOUGH_DATA,
)

/** Rising / Plateau / Falling / Needs more data: a count each and the first few names with their weekly change; a name opens the machine. */
@Composable
internal fun TrendSummaryCard(
    trends: List<MachineTrend>,
    onOpenMachine: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val kg = stringResource(R.string.trend_unit_kg)
    StatsCard(stringResource(R.string.stats_trends_title), modifier) {
        NoteLine(stringResource(R.string.stats_trends_note))
        TREND_ORDER.forEach { verdict ->
            val group = trends.filter { it.result.verdict == verdict }
            if (group.isEmpty()) return@forEach
            Text(
                stringResource(R.string.stats_trends_group, trendGroupLabel(verdict), group.size),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            // Machines that still need data have no slope worth showing, so only the count says it.
            if (verdict != TrendVerdict.NOT_ENOUGH_DATA) {
                group.take(TREND_NAMES_SHOWN).forEach { trend ->
                    val fit = trend.result.fit
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMachine(trend.machineId) }
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            trend.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (fit != null) {
                            Text(
                                slopeText(fit.slopePerWeek, kg, ::formatEstimate),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (group.size > TREND_NAMES_SHOWN) {
                    NoteLine(stringResource(R.string.stats_trends_more, group.size - TREND_NAMES_SHOWN))
                }
            }
        }
    }
}

@Composable
private fun trendGroupLabel(verdict: TrendVerdict): String = stringResource(
    when (verdict) {
        TrendVerdict.RISING -> R.string.trend_group_rising
        TrendVerdict.FALLING -> R.string.trend_group_falling
        TrendVerdict.PLATEAU -> R.string.trend_group_plateau
        TrendVerdict.NOT_ENOUGH_DATA -> R.string.trend_group_not_enough
    },
)
