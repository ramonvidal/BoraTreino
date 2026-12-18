package com.boratreino.feature.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.TrendVerdict
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import java.time.LocalDate
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

private const val QUICK_WEIGHT_SIZE = 44
private val HighlightShape = RoundedCornerShape(20.dp)

/** The highlighted container of the weight cards: a BrandSoft fill with a Brand border. */
@Composable
internal fun HighlightCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.secondaryContainer, HighlightShape)
            .border(1.dp, colors.primary, HighlightShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** "today", "yesterday" or "6 days ago" for a whole number of [days]. */
@Composable
internal fun daysAgoText(days: Int): String = when (days) {
    0 -> stringResource(R.string.progress_today)
    1 -> stringResource(R.string.body_yesterday)
    else -> pluralStringResource(R.plurals.progress_days_ago, days, days)
}

/** "-3.1 kg in the period · rising 0.3 kg per week": the change and the sure trend, whichever exist; null when neither. */
@Composable
internal fun weightChangeLine(weights: List<WeightEntry>, from: LocalDate?): String? {
    val series = weightSeries(weights, from)
    val change = weightChange(series)?.let { stringResource(R.string.stats_weight_change, signedDecimal(it)) }
    val trend = weightTrend(series)?.let { trend ->
        val amount = stringResource(R.string.stats_weight_value, formatDecimal(trend.perWeekKg, 1))
        when (trend.verdict) {
            TrendVerdict.RISING -> stringResource(R.string.stats_trend_u2_rising, amount)
            TrendVerdict.FALLING -> stringResource(R.string.stats_trend_u2_falling, amount)
            else -> stringResource(R.string.stats_trend_u2_plateau)
        }
    }
    return when {
        change != null && trend != null -> stringResource(R.string.progress_detail_pair, change, trend)
        else -> change ?: trend
    }
}

/**
 * The first card of the Summary tab, always shown: the owner's own numbers, with a way to log them in one tap.
 * "YOUR BODY" in the brand colour, the latest weight large (or "Log your weight"), a line with the change in the
 * period and how long ago it was logged, a small sparkline of the period's weights, then "+ Weight" (primary) and
 * "+ Measurement" (outlined). Drawn from its arguments alone.
 */
@Composable
internal fun BodyQuickCard(
    weights: List<WeightEntry>,
    from: LocalDate?,
    today: LocalDate,
    onLogWeight: () -> Unit,
    onLogMeasurement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val latest = latestWeight(weights)
    val series = weightSeries(weights, from)
    val change = weightChange(series)?.let { stringResource(R.string.stats_weight_change, signedDecimal(it)) }
    val last = daysSinceLastWeight(weights, today)?.let { stringResource(R.string.body_last, daysAgoText(it)) }
    val detail = when {
        change != null && last != null -> stringResource(R.string.progress_detail_pair, change, last)
        else -> change ?: last
    }
    HighlightCard(modifier) {
        Text(
            stringResource(R.string.body_quick_title).uppercase(Locale.getDefault()),
            style = captionStyle(),
            color = colors.primary,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (latest == null) {
                    Text(
                        stringResource(R.string.body_quick_log_prompt),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(formatDecimal(latest.kg, 1), style = numberStyle(QUICK_WEIGHT_SIZE))
                        Text(
                            stringResource(R.string.body_unit_kg),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            if (series.size >= 2) {
                ExerciseSparkline(
                    series.map { it.second },
                    stringResource(
                        R.string.stats_weight_chart,
                        stringResource(R.string.progress_metric_weight),
                        formatDecimal(series.first().second, 1),
                        formatDecimal(series.last().second, 1),
                    ),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoraButton(
                text = stringResource(R.string.body_action_weight),
                onClick = onLogWeight,
                modifier = Modifier.weight(1f),
                leadingIcon = CoreUiR.drawable.ic_add,
            )
            BoraButton(
                text = stringResource(R.string.body_action_measurement),
                onClick = onLogMeasurement,
                modifier = Modifier.weight(1f),
                style = BoraButtonStyle.Tonal,
                leadingIcon = CoreUiR.drawable.ic_add,
            )
        }
    }
}
