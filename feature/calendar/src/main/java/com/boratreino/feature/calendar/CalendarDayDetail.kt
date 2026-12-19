package com.boratreino.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.boratreino.core.model.DayKind
import com.boratreino.core.model.SessionDetail
import com.boratreino.core.model.SessionTimeRules
import com.boratreino.core.model.SetSummary
import com.boratreino.core.model.working
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.BoraCard
import com.boratreino.core.ui.MoveButtons
import com.boratreino.core.ui.RoutineBadge
import com.boratreino.core.ui.summaryLabel
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

/** A hairline between rows of one card. */
@Composable
private fun Hairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Monolito.Line))
}

/** The selected day: a heading, then the action first (plan / add), the sessions and the plans. */
@Composable
internal fun DayDetail(state: CalendarUiState, actions: CalendarActions) {
    val titleFormat = remember { DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()) }
    Text(
        state.selected.format(titleFormat),
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        letterSpacing = 0.04.em,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val isPast = state.selected.isBefore(state.today)
    val isToday = state.selected == state.today
    if (state.sessions.isNotEmpty()) {
        state.sessions.forEach { detail -> SessionCard(detail, state, actions) }
    } else if (state.loaded && isPast) {
        BoraCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.calendar_nothing_logged),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BoraButton(
                    text = stringResource(R.string.calendar_add_training),
                    onClick = actions.onAddTraining,
                    modifier = Modifier.fillMaxWidth(),
                    style = BoraButtonStyle.Tonal,
                    leadingIcon = CoreUiR.drawable.ic_add,
                )
            }
        }
    }
    if (state.loaded && !isPast) {
        PlanSection(
            planned = state.planned[state.selected].orEmpty(),
            // What the rotation and the fixed days put on the day, besides its plans (today: what is not trained yet).
            // A routine already logged on the day (the session in progress, too) is not suggested again.
            projected = (listOfNotNull(state.projected[state.selected]) + state.projectedMore[state.selected].orEmpty())
                .filter { p -> state.sessions.none { it.session.routineId == p.routineId } },
            routines = state.routines,
            hasSessions = state.sessions.isNotEmpty(),
            offerAdd = isToday && state.sessions.isEmpty(),
            actions = actions,
        )
    }
    if (state.training != null || state.energy != null) TrainingEnergyCard(state)
}

/** The training kcal numbers (big) with their quiet lines, and the day's energy line. */
@Composable
private fun TrainingEnergyCard(state: CalendarUiState) {
    BoraCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val format = NumberFormat.getIntegerInstance()
            val quiet = MaterialTheme.typography.bodySmall
            val tint = MaterialTheme.colorScheme.onSurfaceVariant
            state.training?.let { training ->
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Bottom) {
                    BigNumber(format.format(training.gross), "kcal")
                    BigNumber("+" + format.format(training.net), "kcal")
                }
                Text(
                    stringResource(R.string.calendar_training_burn, format.format(training.gross), format.format(training.net)),
                    style = quiet,
                    color = tint,
                )
                if (training.strength > 0 && training.cardio > 0) {
                    Text(
                        stringResource(R.string.calendar_training_split, format.format(training.strength), format.format(training.cardio)),
                        style = quiet,
                        color = tint,
                    )
                }
            }
            state.energy?.let { energy ->
                val amount = format.format(energy.kcal)
                Text(
                    if (energy.kind == DayKind.REST) stringResource(R.string.calendar_energy_rest, amount)
                    else stringResource(R.string.calendar_energy_day, amount),
                    style = quiet,
                    color = tint,
                )
            }
        }
    }
}

/** A big number in the display font with its unit under it. */
@Composable
private fun BigNumber(value: String, unit: String) {
    Column {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = Numbers,
            fontSize = 30.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Today or later: the planned routines as rows (letter, name, move, remove), then the rotation's and the fixed days' muted suggestions, then "Plan a workout" while routines
 * are left (filled when nothing is logged yet, tonal otherwise). Today with nothing logged also offers "Add a workout".
 */
@Composable
private fun PlanSection(
    planned: List<PlannedUi>,
    projected: List<ProjectedUi>,
    routines: List<RoutineChoiceUi>,
    hasSessions: Boolean,
    offerAdd: Boolean,
    actions: CalendarActions,
) {
    if (planned.isNotEmpty()) {
        Column(Modifier.fillMaxWidth()) {
            planned.forEachIndexed { index, item ->
                if (index > 0) Hairline()
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (item.shortName.isNotBlank()) {
                        RoutineBadge(item.shortName, selected = false, modifier = Modifier.padding(end = 12.dp))
                    }
                    Text(item.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (planned.size >= 2) {
                        MoveButtons(
                            canMoveUp = index > 0,
                            canMoveDown = index < planned.lastIndex,
                            onUp = { actions.onMovePlanned(item.routineId, true) },
                            onDown = { actions.onMovePlanned(item.routineId, false) },
                        )
                    }
                    IconButton(onClick = { actions.onUnplan(item.routineId) }, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(CoreUiR.drawable.ic_close), stringResource(R.string.calendar_plan_remove))
                    }
                }
            }
        }
    }
    if (projected.isNotEmpty()) {
        Column(Modifier.fillMaxWidth()) {
            projected.forEachIndexed { index, item ->
                if (index > 0) Hairline()
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (item.shortName.isNotBlank()) {
                        RoutineBadge(item.shortName, selected = false, modifier = Modifier.padding(end = 12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(if (item.inRotation) R.string.calendar_from_rotation else R.string.calendar_fixed_day),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (routines.any { r -> planned.none { it.routineId == r.id } }) {
        BoraButton(
            text = stringResource(R.string.calendar_plan_workout),
            onClick = actions.onOpenPlanChooser,
            modifier = Modifier.fillMaxWidth(),
            style = if (hasSessions) BoraButtonStyle.Tonal else BoraButtonStyle.Filled,
            leadingIcon = CoreUiR.drawable.ic_add,
        )
    }
    if (offerAdd) {
        BoraButton(
            text = stringResource(R.string.calendar_add_training),
            onClick = actions.onAddTraining,
            modifier = Modifier.fillMaxWidth(),
            style = BoraButtonStyle.Tonal,
            leadingIcon = CoreUiR.drawable.ic_add,
        )
    }
}


/** A finished or open session: routine badge and name, the counts, the time, the exercises, Edit and Delete. */
@Composable
private fun SessionCard(detail: SessionDetail, state: CalendarUiState, actions: CalendarActions) {
    val resources = LocalContext.current.resources
    val timeFormat = remember(state.zone) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()).withZone(state.zone)
    }
    val session = detail.session
    // Warm-ups are not counted: only working sets, and exercises that have some.
    val setCount = detail.machines.sumOf { it.sets.working().size }
    val machineCount = detail.machines.count { it.sets.working().isNotEmpty() }
    val routineName = detail.routine?.name ?: stringResource(R.string.calendar_free_training)
    val counts = stringResource(R.string.calendar_session_counts, resources.machinesText(machineCount), resources.setsText(setCount))
    // A cardio set is logged when the cardio ends, so the card starts where the cardio began.
    val effectiveStart = SessionTimeRules.effectiveStart(session, detail.machines.flatMap { it.sets })
    val start = timeFormat.format(effectiveStart)
    val end = session.endedAt
    val time = when {
        end == null -> stringResource(R.string.calendar_time_open, start)
        end <= effectiveStart -> start
        else -> stringResource(R.string.calendar_time_range, start, timeFormat.format(end))
    }
    val shortName = detail.routine?.shortName.orEmpty()
    BoraCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (shortName.isNotBlank()) {
                    RoutineBadge(shortName, selected = true, modifier = Modifier.padding(end = 12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(routineName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                        if (session.isExtra) ExtraPill()
                    }
                    Text(counts, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(time, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            detail.machines.forEach { entry ->
                val summary = SetSummary.of(entry.sets)
                Hairline()
                // A tap opens the exercise's progress, as on the Progress tab.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { actions.onOpenMachine(entry.machine.id) }
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.machine.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        if (summary != null) {
                            Text(
                                summaryLabel(entry.machine, summary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(
                        painterResource(CoreUiR.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BoraButton(
                    text = stringResource(R.string.calendar_edit),
                    onClick = { actions.onEditSession(session.id) },
                    modifier = Modifier.weight(1f),
                    style = BoraButtonStyle.Tonal,
                    leadingIcon = CoreUiR.drawable.ic_edit,
                )
                DangerTextButton(
                    text = stringResource(R.string.calendar_delete),
                    onClick = { actions.onDeleteSession(session.id) },
                    modifier = Modifier.weight(1f),
                    leadingIcon = CoreUiR.drawable.ic_delete,
                )
            }
        }
    }
}

/** A small "Extra" pill next to the routine name of an extra workout. */
@Composable
private fun ExtraPill() {
    Text(
        stringResource(R.string.calendar_extra),
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}
