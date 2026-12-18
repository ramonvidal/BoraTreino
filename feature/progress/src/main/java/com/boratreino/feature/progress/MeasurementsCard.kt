package com.boratreino.feature.progress

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyTrendRules
import com.boratreino.core.model.MeasurementRules
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.TrendRules
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.BoraSwitchColors
import com.boratreino.core.ui.holdRepeat
import kotlinx.coroutines.delay
import java.time.LocalDate
import com.boratreino.core.ui.R as CoreUiR

private const val HISTORY_ENTRIES = 5
private const val UNDO_MILLIS = 5_000L
private const val DEFAULT_START_CM = 80.0

/** The type a fresh card shows: the first one with data, else the waist. */
internal fun defaultMeasurementType(all: List<BodyMeasurement>): MeasurementType =
    MeasurementRules.typesWithData(all).firstOrNull() ?: MeasurementType.WAIST

/** The value the log sheet starts at for [type]: the latest value, else 80 cm. */
internal fun measurementStart(all: List<BodyMeasurement>, type: MeasurementType): Double =
    MeasurementRules.latest(all, type)?.valueCm ?: DEFAULT_START_CM

/** The last [HISTORY_ENTRIES] entries of [type], newest first. */
internal fun measurementHistory(all: List<BodyMeasurement>, type: MeasurementType): List<BodyMeasurement> =
    all.filter { it.type == type }
        .sortedWith(compareByDescending<BodyMeasurement> { it.date }.thenByDescending { it.id })
        .take(HISTORY_ENTRIES)

@Composable
internal fun MeasurementType.label(): String = stringResource(
    when (this) {
        MeasurementType.WAIST -> R.string.stats_measure_waist
        MeasurementType.HIPS -> R.string.stats_measure_hips
        MeasurementType.CHEST -> R.string.stats_measure_chest
        MeasurementType.ARM -> R.string.stats_measure_arm
        MeasurementType.THIGH -> R.string.stats_measure_thigh
        MeasurementType.CALF -> R.string.stats_measure_calf
        MeasurementType.NECK -> R.string.stats_measure_neck
    },
)

@Composable
internal fun MeasureChoice.label(): String = when (this) {
    MeasureChoice.Weight -> stringResource(R.string.progress_metric_weight)
    is MeasureChoice.Tape -> type.label()
}

@Composable
private fun kgText(kg: Double): String = stringResource(R.string.stats_weight_value, formatDecimal(kg, 1))

/** "+0.4" / "-1.2" / "0": one decimal, dropped when whole. */
internal fun signedDecimal(value: Double): String {
    val text = formatDecimal(value, 1)
    return if (value > 0 && !text.startsWith("+")) "+$text" else text
}

@Composable
private fun cmText(valueCm: Double): String = stringResource(R.string.stats_measure_value, formatDecimal(valueCm, 1))

/**
 * Body measurements: type chips, the latest value, its change over the period [from], a line chart,
 * the last entries (each with a delete icon and an Undo row afterwards) and the "Log measurement"
 * button. [selected] null means the default choice. Weight (from [weights], newest first) is the first chip
 * and shows the same things in kg. With [showChips] false (the Body tab, whose tile grid does the choosing) the chip
 * row is left out and the title is the chosen name. Drawn from its arguments alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MeasurementsCard(
    measurements: List<BodyMeasurement>,
    from: LocalDate?,
    today: LocalDate,
    selected: MeasureChoice?,
    onSelect: (MeasureChoice) -> Unit,
    onLog: () -> Unit,
    onDelete: (BodyMeasurement) -> Unit,
    onUndo: (BodyMeasurement) -> Unit,
    modifier: Modifier = Modifier,
    weights: List<WeightEntry> = emptyList(),
    onDeleteWeight: (WeightEntry) -> Unit = {},
    onUndoWeight: (WeightEntry) -> Unit = {},
    showChips: Boolean = true,
) {
    val choice = selected ?: defaultMeasureChoice(weights, measurements)
    var deleted by remember { mutableStateOf<BodyMeasurement?>(null) }
    var deletedWeight by remember { mutableStateOf<WeightEntry?>(null) }
    var smooth by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(deleted) {
        if (deleted != null) {
            delay(UNDO_MILLIS)
            deleted = null
        }
    }
    LaunchedEffect(deletedWeight) {
        if (deletedWeight != null) {
            delay(UNDO_MILLIS)
            deletedWeight = null
        }
    }
    val title = if (showChips) stringResource(R.string.stats_measure_title) else choice.label()
    StatsCard(title, modifier) {
        if (showChips) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MeasureChoice.all.forEach { entry ->
                    BoraChip(label = entry.label(), selected = entry == choice, onClick = { onSelect(entry) })
                }
            }
        }
        when (choice) {
            MeasureChoice.Weight -> WeightBody(
                weights = weights,
                from = from,
                today = today,
                smooth = smooth,
                onSmooth = { smooth = it },
                onDelete = {
                    deletedWeight = it
                    onDeleteWeight(it)
                },
            )
            is MeasureChoice.Tape -> TapeBody(
                measurements = measurements,
                type = choice.type,
                from = from,
                today = today,
                smooth = smooth,
                onSmooth = { smooth = it },
                onDelete = {
                    deleted = it
                    onDelete(it)
                },
            )
        }
        deleted?.let { gone ->
            UndoRow(R.string.stats_measure_deleted, onUndo = {
                onUndo(gone)
                deleted = null
            })
        }
        deletedWeight?.let { gone ->
            UndoRow(R.string.stats_weight_deleted, onUndo = {
                onUndoWeight(gone)
                deletedWeight = null
            })
        }
        BoraButton(
            text = stringResource(R.string.stats_measure_log),
            onClick = onLog,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = CoreUiR.drawable.ic_add,
        )
    }
}

@Composable
private fun UndoRow(@StringRes messageRes: Int, onUndo: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(messageRes),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        BoraButton(text = stringResource(CoreUiR.string.undo), onClick = onUndo, style = BoraButtonStyle.Text)
    }
}

/** What one chip shows besides its history: the latest value, the change, the chart, the smooth switch and the trend. */
@Composable
private fun MeasureSeries(
    latestText: String,
    changeText: String?,
    points: List<Pair<LocalDate, Double>>,
    name: String,
    @StringRes chartRes: Int,
    @StringRes valueRes: Int,
    today: LocalDate,
    smooth: Boolean,
    onSmooth: (Boolean) -> Unit,
) {
    Text(latestText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    changeText?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (points.size >= 2) {
        val smoothed = remember(points, smooth) {
            if (smooth) BodyTrendRules.ewma(points).map { it.second } else null
        }
        MeasurementChart(points.map { it.second }, name, smoothed = smoothed, descriptionRes = chartRes)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Text(formatShortDate(points.first().first, today), style = MaterialTheme.typography.labelMedium, color = muted)
            Text(formatShortDate(points.last().first, today), style = MaterialTheme.typography.labelMedium, color = muted)
        }
        SmoothSwitch(smooth, onChange = onSmooth)
    }
    val trend = remember(points) { TrendRules.verdict(points, minPoints = BodyTrendRules.MIN_BODY_POINTS) }
    Text(
        trendVerdictText(trend, valueRes, digits = 1, noun = TrendNoun.MEASUREMENTS),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        stringResource(R.string.stats_measure_history),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EmptyLine(@StringRes textRes: Int) {
    Text(
        stringResource(textRes),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 6.dp),
    )
}

@Composable
private fun TapeBody(
    measurements: List<BodyMeasurement>,
    type: MeasurementType,
    from: LocalDate?,
    today: LocalDate,
    smooth: Boolean,
    onSmooth: (Boolean) -> Unit,
    onDelete: (BodyMeasurement) -> Unit,
) {
    val latest = MeasurementRules.latest(measurements, type)
    if (latest == null) {
        EmptyLine(R.string.stats_measure_empty)
        return
    }
    val series = MeasurementRules.series(measurements, type, from)
    val points = remember(series) { series.map { it.date to it.valueCm } }
    MeasureSeries(
        latestText = cmText(latest.valueCm),
        changeText = MeasurementRules.change(series)?.let {
            stringResource(R.string.stats_measure_change, signedPercentNumber(it))
        },
        points = points,
        name = type.label(),
        chartRes = R.string.stats_measure_chart,
        valueRes = R.string.stats_measure_value,
        today = today,
        smooth = smooth,
        onSmooth = onSmooth,
    )
    measurementHistory(measurements, type).forEach { entry ->
        MeasurementRow(entry, today, onDelete = { onDelete(entry) })
    }
}

@Composable
private fun WeightBody(
    weights: List<WeightEntry>,
    from: LocalDate?,
    today: LocalDate,
    smooth: Boolean,
    onSmooth: (Boolean) -> Unit,
    onDelete: (WeightEntry) -> Unit,
) {
    val latest = latestWeight(weights)
    if (latest == null) {
        EmptyLine(R.string.stats_weight_empty)
        return
    }
    val points = remember(weights, from) { weightSeries(weights, from) }
    MeasureSeries(
        latestText = kgText(latest.kg),
        changeText = weightChange(points)?.let { stringResource(R.string.stats_weight_change, signedDecimal(it)) },
        points = points,
        name = stringResource(R.string.progress_metric_weight),
        chartRes = R.string.stats_weight_chart,
        valueRes = R.string.stats_weight_value,
        today = today,
        smooth = smooth,
        onSmooth = onSmooth,
    )
    weightHistory(weights).forEach { entry ->
        ValueRow(
            dateText = formatShortDate(entry.date, today),
            valueText = kgText(entry.kg),
            deleteDescriptionRes = R.string.stats_weight_delete,
            onDelete = { onDelete(entry) },
        )
    }
}

@Composable
private fun MeasurementRow(entry: BodyMeasurement, today: LocalDate, onDelete: () -> Unit) {
    ValueRow(
        dateText = formatShortDate(entry.date, today),
        valueText = cmText(entry.valueCm),
        deleteDescriptionRes = R.string.stats_measure_delete,
        onDelete = onDelete,
    )
}

@Composable
private fun ValueRow(dateText: String, valueText: String, @StringRes deleteDescriptionRes: Int, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(dateText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(valueText, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onDelete) {
            Icon(
                painterResource(CoreUiR.drawable.ic_delete),
                contentDescription = stringResource(deleteDescriptionRes, dateText),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The "Smooth" switch under the chart: draws the smoothed line (see [BodyTrendRules.ewma]) over the raw points. */
@Composable
private fun SmoothSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.stats_measure_smooth),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onChange, colors = BoraSwitchColors())
    }
}

/**
 * A simple line over [values] (oldest first): Ink line, the last point a green dot. With [smoothed]
 * (same length) the raw values become small dots and the smoothed line is the main one.
 */
@Composable
internal fun MeasurementChart(
    values: List<Double>,
    name: String,
    modifier: Modifier = Modifier,
    smoothed: List<Double>? = null,
    digits: Int = 1,
    @StringRes descriptionRes: Int = R.string.stats_measure_chart,
) {
    val description = stringResource(
        descriptionRes,
        name,
        formatDecimal(values.first(), digits),
        formatDecimal(values.last(), digits),
    )
    val lineColor = MaterialTheme.colorScheme.primary
    val dotColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier
            .fillMaxWidth()
            .height(120.dp)
            .semantics { contentDescription = description },
    ) {
        val dotRadius = 5.dp.toPx()
        val grid = 1.dp.toPx()
        drawLine(gridColor, Offset(0f, size.height - grid / 2f), Offset(size.width, size.height - grid / 2f), strokeWidth = grid)
        val inset = dotRadius + 2.dp.toPx()
        val line = smoothed?.takeIf { it.size == values.size } ?: values
        val low = minOf(values.min(), line.min())
        val high = maxOf(values.max(), line.max())
        val rawOffsets = chartOffsets(values, low, high, size.width, size.height, inset)
        val lineOffsets = if (line === values) rawOffsets else chartOffsets(line, low, high, size.width, size.height, inset)
        if (line !== values) {
            rawOffsets.forEach { drawCircle(lineColor.copy(alpha = 0.35f), 3.dp.toPx(), it) }
        }
        if (lineOffsets.size >= 2) {
            val path = Path().apply {
                moveTo(lineOffsets.first().x, lineOffsets.first().y)
                for (i in 1 until lineOffsets.size) lineTo(lineOffsets[i].x, lineOffsets[i].y)
            }
            drawPath(path, lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        lineOffsets.lastOrNull()?.let { drawCircle(dotColor, dotRadius, it) }
    }
}

/** Points of [values] spread over the width, scaled between [low] and [high] (shared by several lines). */
private fun chartOffsets(values: List<Double>, low: Double, high: Double, width: Float, height: Float, inset: Float): List<Offset> =
    values.mapIndexed { index, value ->
        val x = if (values.size == 1) width / 2f else inset + (width - 2f * inset) * index / (values.size - 1)
        val y = if (high <= low) height / 2f else inset + (height - 2f * inset) * (1f - ((value - low) / (high - low)).toFloat())
        Offset(x, y)
    }

/** The bottom sheet around [LogMeasurementContent]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LogMeasurementSheet(
    measurements: List<BodyMeasurement>,
    initialChoice: MeasureChoice,
    onSave: (MeasureChoice, Double) -> Unit,
    onDismiss: () -> Unit,
    weights: List<WeightEntry> = emptyList(),
    profileWeightKg: Double? = null,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LogMeasurementContent(measurements, initialChoice, onSave, weights = weights, profileWeightKg = profileWeightKg)
    }
}

/**
 * Chips (weight first), a big value with minus and plus (no keyboard) and Save. Starts at the choice's latest value:
 * for tape 80 cm and steps of 0.5; for weight the latest weight, else the profile's, else 75 kg, steps of 0.1 kg.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LogMeasurementContent(
    measurements: List<BodyMeasurement>,
    initialChoice: MeasureChoice,
    onSave: (MeasureChoice, Double) -> Unit,
    modifier: Modifier = Modifier,
    weights: List<WeightEntry> = emptyList(),
    profileWeightKg: Double? = null,
) {
    var choice by remember { mutableStateOf(initialChoice) }
    var value by remember(choice) {
        mutableDoubleStateOf(
            when (val c = choice) {
                MeasureChoice.Weight -> weightStart(weights, profileWeightKg)
                is MeasureChoice.Tape -> measurementStart(measurements, c.type)
            },
        )
    }
    val isWeight = choice == MeasureChoice.Weight
    Column(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.stats_measure_log), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MeasureChoice.all.forEach { entry ->
                BoraChip(label = entry.label(), selected = entry == choice, onClick = { choice = entry })
            }
        }
        val valueDescription = stringResource(if (isWeight) R.string.stats_weight_value_description else R.string.stats_measure_value_description)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            StepButton(CoreUiR.drawable.ic_remove, stringResource(CoreUiR.string.stepper_minus, valueDescription)) {
                value = if (isWeight) clampWeightKg(value - WEIGHT_STEP_KG) else MeasurementRules.clamp(value - MeasurementRules.STEP_CM)
            }
            Text(
                if (isWeight) kgText(value) else cmText(value),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { contentDescription = valueDescription },
            )
            StepButton(CoreUiR.drawable.ic_add, stringResource(CoreUiR.string.stepper_plus, valueDescription)) {
                value = if (isWeight) clampWeightKg(value + WEIGHT_STEP_KG) else MeasurementRules.clamp(value + MeasurementRules.STEP_CM)
            }
        }
        Spacer(Modifier.height(4.dp))
        BoraButton(
            text = stringResource(CoreUiR.string.save),
            onClick = { onSave(choice, value) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .holdRepeat(description) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(28.dp),
        )
    }
}
