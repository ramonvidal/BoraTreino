package com.boratreino.feature.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.GroupSets
import com.boratreino.core.model.MuscleSetRules
import com.boratreino.core.model.StatsReport
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.label
import com.boratreino.core.ui.theme.Numbers

/** The bars run from 0 to this many sets, so the 10 to 20 band sits in the middle with room above it. */
private const val BAR_SCALE_SETS = 22.0

/** Blocks of the two chips: this week, and the last four weeks. */
private const val THIS_WEEK_BLOCKS = 1
private const val FOUR_WEEKS_BLOCKS = 4

private val BarHeight = 10.dp
private val BarRowHeight = 16.dp
private val DashLength = 3.dp
private val BandStroke = 1.5.dp

/** The 10 to 20 band is shaded on the track so it reads at a glance, not only by its dashed edges. */
private const val BAND_FILL_ALPHA = 0.14f

/**
 * "Sets per muscle group": a chip row (this week or the last four weeks), one bar per group on a 0 to 22 sets scale
 * with the 10 to 20 band dashed, and the value to the right ("14 sets"; one decimal only when not whole), Ink from
 * [MuscleSetRules.TARGET_LOW] and Muted below it. Every group shows, zeros included.
 *
 * With [expandable] a tap on a group opens its exercises ("Leg press 6 sets"), and a tap on an exercise calls
 * [onOpenMachine]. Without it (the Overview) a tap anywhere on the card calls [onOpen].
 */
@Composable
internal fun MuscleSetsCard(
    report: StatsReport,
    machineNames: Map<Long, String>,
    expandable: Boolean,
    modifier: Modifier = Modifier,
    onOpenMachine: (Long) -> Unit = {},
    onOpen: (() -> Unit)? = null,
) {
    var blocks by rememberSaveable { mutableIntStateOf(THIS_WEEK_BLOCKS) }
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = MuscleSetRules.groups(report, blocks)
    val colors = StatsPalette.muscleColors()
    val cardModifier = if (onOpen != null) modifier.clickable(onClick = onOpen) else modifier
    StatsCard(stringResource(R.string.muscle_sets_title), cardModifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BoraChip(
                label = stringResource(R.string.muscle_sets_this_week),
                selected = blocks == THIS_WEEK_BLOCKS,
                onClick = { blocks = THIS_WEEK_BLOCKS },
            )
            BoraChip(
                label = stringResource(R.string.stats_period_4w),
                selected = blocks == FOUR_WEEKS_BLOCKS,
                onClick = { blocks = FOUR_WEEKS_BLOCKS },
            )
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { group ->
                val open = expandable && openGroup == group.muscleGroup.name
                GroupRow(
                    group = group,
                    color = colors.getValue(group.muscleGroup),
                    onClick = if (expandable && group.exercises.isNotEmpty()) {
                        { openGroup = if (open) null else group.muscleGroup.name }
                    } else {
                        null
                    },
                )
                if (open) {
                    group.exercises.forEach { exercise ->
                        ExerciseRow(
                            name = machineNames[exercise.machineId] ?: "#${exercise.machineId}",
                            sets = exercise.setsPerWeek,
                            onClick = { onOpenMachine(exercise.machineId) },
                        )
                    }
                }
            }
        }
        NoteLine(
            stringResource(R.string.muscle_sets_hint, MuscleSetRules.TARGET_LOW, MuscleSetRules.TARGET_HIGH) +
                if (expandable) " " + stringResource(R.string.muscle_sets_hint_expand) else "",
        )
    }
}

@Composable
private fun GroupRow(group: GroupSets, color: Color, onClick: (() -> Unit)?) {
    val scheme = MaterialTheme.colorScheme
    val track = StatsPalette.track()
    val band = scheme.onSurfaceVariant
    val bandFill = scheme.onSurface.copy(alpha = BAND_FILL_ALPHA)
    val sets = group.setsPerWeek
    val valueColor = if (sets >= MuscleSetRules.TARGET_LOW) scheme.onSurface else scheme.onSurfaceVariant
    val rowModifier = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Column(rowModifier.fillMaxWidth().heightIn(min = 40.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                group.muscleGroup.label(),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                setsText(sets),
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = Numbers),
                color = valueColor,
            )
        }
        Canvas(Modifier.fillMaxWidth().height(BarRowHeight)) {
            val barHeight = BarHeight.toPx()
            val top = (size.height - barHeight) / 2f
            val radius = CornerRadius(barHeight / 2f)
            drawRoundRect(track, Offset(0f, top), Size(size.width, barHeight), radius)
            val low = (size.width * (MuscleSetRules.TARGET_LOW / BAR_SCALE_SETS)).toFloat()
            val high = (size.width * (MuscleSetRules.TARGET_HIGH / BAR_SCALE_SETS)).toFloat()
            drawRect(bandFill, Offset(low, top), Size(high - low, barHeight))
            if (sets > 0.0) {
                val width = (size.width * (sets / BAR_SCALE_SETS).coerceAtMost(1.0)).toFloat().coerceAtLeast(barHeight)
                drawRoundRect(color, Offset(0f, top), Size(width, barHeight), radius)
            }
            val dash = PathEffect.dashPathEffect(floatArrayOf(DashLength.toPx(), DashLength.toPx()))
            listOf(low, high).forEach { x ->
                drawLine(band, Offset(x, 0f), Offset(x, size.height), strokeWidth = BandStroke.toPx(), pathEffect = dash)
            }
        }
    }
}

@Composable
private fun ExerciseRow(name: String, sets: Double, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(setsText(sets), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "14 sets", "0,5 sets"; one decimal only when the average is not a whole number. */
@Composable
private fun setsText(sets: Double): String =
    pluralStringResource(R.plurals.muscle_sets_value, if (sets == 1.0) 1 else 2, formatDecimal(sets, 1))
