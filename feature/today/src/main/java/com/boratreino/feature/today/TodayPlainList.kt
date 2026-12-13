package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.BoraCard
import com.boratreino.core.ui.Mascot
import com.boratreino.core.ui.label
import com.boratreino.core.ui.summaryLabel
import java.time.format.TextStyle
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

/** App name and the date in large type; used by the screen without any routine and without a session. */
private fun LazyListScope.plainHeader(state: TodayUiState) {
    item(key = "today_header") {
        val date = dateText(state.today)
        Column(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp)) {
            Text(
                stringResource(R.string.today_app_name),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (date != null) {
                Text(date, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** No routines and no session: the mascot above the message, the recent exercises and the main action. */
internal fun LazyListScope.emptyToday(state: TodayUiState, actions: TodayActions) {
    plainHeader(state)
    energyLine(state.energy)
    item(key = "mascot") {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Mascot(state.mascotSex, size = 120.dp) }
    }
    item(key = "setup") {
        BoraButton(
            text = stringResource(R.string.today_setup),
            onClick = actions.onStartSetup,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    recentList(state.recent, actions, R.string.today_pick_to_start)
    item(key = "all") { AddButton(stringResource(R.string.today_all_machines), actions.onAllMachines) }
}

/** The recent exercises in one card under a title (no session yet). */
private fun LazyListScope.recentList(recent: List<com.boratreino.core.model.Machine>, actions: TodayActions, title: Int) {
    item(key = "title") {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
    if (recent.isNotEmpty()) {
        item(key = "recent") {
            BoraCard(Modifier.fillMaxWidth()) {
                recent.forEachIndexed { index, machine ->
                    if (index > 0) RowDivider()
                    PlainExerciseRow(
                        machine = machine,
                        supporting = machine.muscleGroup.label(),
                        onClick = { actions.onOpenMachine(machine.id) },
                    )
                }
            }
        }
    }
}

/** An open session without a routine (or no routine chosen): the free-training hero and the session's exercises. */
internal fun LazyListScope.freeSession(
    state: TodayUiState,
    session: SessionUi?,
    routines: RoutineUi?,
    actions: TodayActions,
) {
    item(key = "hero") {
        val resources = LocalContext.current.resources
        HeroCard(
            date = dateText(state.today),
            title = stringResource(R.string.today_hero_free),
            subtitle = session?.let { resources.machinesAndSets(it.machineCount, it.setCount) },
            ringFraction = null,
        ) {
            if (routines != null) RoutineSwitcher(routines, actions.onChooseRoutine, actions.onExtra)
            BoraButton(
                text = stringResource(R.string.today_add_machine),
                onClick = actions.onAddMachine,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = CoreUiR.drawable.ic_add,
            )
            if (session != null) {
                BoraButton(
                    text = stringResource(R.string.today_hero_finish),
                    onClick = actions.onDone,
                    modifier = Modifier.fillMaxWidth(),
                    style = BoraButtonStyle.Text,
                )
            }
        }
    }
    if (session != null) {
        item(key = "session") {
            BoraCard(Modifier.fillMaxWidth()) { SessionRows(session.machines, actions) }
        }
    } else {
        recentList(state.recent, actions, R.string.today_pick_to_start)
    }
    energyLine(state.energy)
}

/** The session's exercises as rows of one card. */
@Composable
internal fun SessionRows(machines: List<SessionMachineUi>, actions: TodayActions) {
    machines.forEachIndexed { index, item ->
        if (index > 0) RowDivider()
        PlainExerciseRow(
            machine = item.machine,
            supporting = item.summary?.let { summaryLabel(item.machine, it) },
            onClick = { actions.onOpenMachine(item.machine.id) },
        )
    }
}

/** A tappable row: picture, bold name and one muted line. */
@Composable
private fun PlainExerciseRow(
    machine: com.boratreino.core.model.Machine,
    supporting: String?,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowThumb(machine)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(machine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Rest day: the mascot, the next training and a tonal "Train anyway". No exercise list. */
internal fun LazyListScope.restDay(state: TodayUiState, routines: RoutineUi, actions: TodayActions) {
    item(key = "rest") {
        Column(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Mascot(state.mascotSex, size = 140.dp)
            Text(
                stringResource(R.string.today_rest_day),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            val upcoming = routines.upcoming
            if (upcoming != null) {
                val day = if (upcoming.tomorrow) {
                    stringResource(R.string.today_tomorrow)
                } else {
                    upcoming.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                }
                Text(
                    stringResource(R.string.today_next_training, day, upcoming.routineName),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    item(key = "train_anyway") {
        val chip = routines.chips.firstOrNull { it.suggested } ?: routines.chips.firstOrNull()
        BoraButton(
            text = stringResource(R.string.today_train_anyway),
            onClick = { actions.onChooseRoutine(if (chip != null) RoutineChoice.Chosen(chip.id) else RoutineChoice.Free) },
            modifier = Modifier.fillMaxWidth(),
            style = BoraButtonStyle.Tonal,
        )
    }
    energyLine(state.energy)
}
