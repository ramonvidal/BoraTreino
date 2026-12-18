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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.BodyInsightRules
import com.boratreino.core.model.GroupSets
import com.boratreino.core.model.MuscleRecency
import com.boratreino.core.model.MuscleSetRules
import com.boratreino.core.model.StatsReport
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.label
import com.boratreino.core.ui.theme.Numbers

/** The bars run from 0 to this many sets, so the 10 to 20 band sits in the middle with room above it. */
private const val BAR_SCALE_SETS = 22.0

private val BarHeight = 10.dp
private val BarRowHeight = 16.dp
private val DashLength = 3.dp
private val BandStroke = 1.5.dp

/** The 10 to 20 band is shaded on the track so it reads at a glance, not only by its dashed edges. */
private const val BAND_FILL_ALPHA = 0.14f

/**
 * "Sets per muscle group" over the tab's period (one week: that week; longer: the average week, said in a line
 * under the title), one bar per group on a 0 to 22 sets scale
 * with the 10 to 20 band dashed, and the value to the right ("14 sets"; one decimal only when not whole), Ink from
 * [MuscleSetRules.TARGET_LOW] and Muted below it. Every group shows, zeros included. After the group's name comes how
 * long ago it was trained ("Legs · 3 days ago"), from the report's recency.
 *
 * A tap on a group opens its exercises ("Leg press 6 sets"), and a tap on an exercise calls [onOpenMachine].
 * At the top, "Bars | Map" (only when there is muscle data): Map swaps the bars for the body map and the list of
 * muscles under it, inside the same card. The choice is saved across rotation.
 */
@Composable
internal fun MuscleSetsCard(
    report: StatsReport,
    machineNames: Map<Long, String>,
    modifier: Modifier = Modifier,
    onOpenMachine: (Long) -> Unit = {},
) {
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var mapView by rememberSaveable { mutableStateOf(false) }
    // The tab's period picks the weeks: one week shows that week, a longer period its average week.
    val weeks = report.weeks.size
    val groups = MuscleSetRules.groups(report, weeks)
    val recency = report.recency.associateBy { it.muscleGroup }
    val colors = StatsPalette.muscleColors()
    val hasMap = BodyInsightRules.muscleDetailLoad(report).values.any { it > 0 }
    val showMap = mapView && hasMap
    StatsCard(stringResource(R.string.muscle_sets_title), modifier) {
        if (hasMap) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BoraChip(label = stringResource(R.string.muscle_sets_view_bars), selected = !showMap, onClick = { mapView = false })
                BoraChip(label = stringResource(R.string.muscle_sets_view_map), selected = showMap, onClick = { mapView = true })
            }
        }
        if (showMap) {
            SubTitle(stringResource(R.string.stats_body_title))
            BodyMapBody(report)
            SubTitle(stringResource(R.string.stats_muscles_title))
            MusclesBody(report)
            return@StatsCard
        }
        if (weeks > 1) {
            Text(
                stringResource(R.string.muscle_sets_average, weeks),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { group ->
                val open = openGroup == group.muscleGroup.name
                GroupRow(
                    group = group,
                    color = colors.getValue(group.muscleGroup),
                    recency = recency[group.muscleGroup],
                    onClick = if (group.exercises.isNotEmpty()) {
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
                " " + stringResource(R.string.muscle_sets_hint_expand),
        )
    }
}

@Composable
private fun SubTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun GroupRow(group: GroupSets, color: Color, recency: MuscleRecency?, onClick: (() -> Unit)?) {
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
    Column(rowModifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                groupTitle(group.muscleGroup.label(), recency),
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

/** "Legs", then, muted and smaller, " · 3 days ago" (or " · never"); just the name when the report has no recency for it. */
@Composable
private fun groupTitle(name: String, recency: MuscleRecency?): AnnotatedString {
    if (recency == null) return AnnotatedString(name)
    val days = recency.daysSince
    val ago = if (days == null) stringResource(R.string.muscle_sets_never) else daysAgoText(days)
    val muted = SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.bodySmall.fontSize)
    return buildAnnotatedString {
        append(name)
        withStyle(muted) { append(" · $ago") }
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
