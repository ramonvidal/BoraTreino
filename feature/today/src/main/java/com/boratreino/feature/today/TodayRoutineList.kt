package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.MachineKind
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.BoraCard
import com.boratreino.core.ui.MoveButtons
import com.boratreino.core.ui.summaryLabel
import com.boratreino.core.ui.targetText
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.R as CoreUiR

/** Today with an active routine: the hero, the exercise list, the quiet actions and the energy line. */
internal fun LazyListScope.routineToday(state: TodayUiState, routines: RoutineUi, actions: TodayActions) {
    val editing = state.editing
    item(key = "hero") { RoutineHero(state, routines, actions) }
    item(key = "list") {
        BoraCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.today_exercises_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (routines.activeId != null && !editing) {
                    QuietTextButton(
                        text = stringResource(R.string.today_edit_ficha),
                        onClick = actions.onStartEditing,
                        leadingIcon = CoreUiR.drawable.ic_edit,
                    )
                }
            }
            routines.machines.forEachIndexed { index, row ->
                if (index > 0) RowDivider()
                RoutineExerciseRow(row, index, routines.machines.lastIndex, editing, actions)
            }
        }
    }
    if (routines.alsoThisSession.isNotEmpty() && !editing) {
        item(key = "also") { SectionTitle(stringResource(R.string.today_also_this_session)) }
        item(key = "also_rows") {
            BoraCard(Modifier.fillMaxWidth()) { SessionRows(routines.alsoThisSession, actions) }
        }
    }
    if (!editing) item(key = "quiet") { QuietActions(state.repeatOffer, actions) }
    energyLine(state.energy)
}

/** The yellow hero of a routine: date, name, progress, the switcher and the one filled button (or the edit-mode controls). */
@Composable
private fun RoutineHero(state: TodayUiState, routines: RoutineUi, actions: TodayActions) {
    val resources = LocalContext.current.resources
    val total = routines.machines.size
    val doneCount = routines.machines.count { it.done }
    val editing = state.editing
    val nextName = routines.machines.firstOrNull { it.machine.id == state.nextExerciseId }?.machine?.name
    HeroCard(
        date = dateText(state.today),
        title = routines.activeName.orEmpty(),
        subtitle = if (total > 0) resources.getQuantityString(R.plurals.today_machines_progress, total, doneCount, total) else null,
        ringFraction = if (total > 0) doneCount.toFloat() / total else null,
    ) {
        RoutineSwitcher(routines, actions.onChooseRoutine, actions.onExtra)
        if (editing) {
            Text(
                stringResource(R.string.today_edit_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = Monolito.Ink,
            )
            BoraButton(
                text = stringResource(R.string.today_done),
                onClick = actions.onFinishEditing,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = CoreUiR.drawable.ic_check,
            )
            BoraButton(
                text = stringResource(R.string.today_edit_sets_reps),
                onClick = actions.onEditRoutine,
                modifier = Modifier.fillMaxWidth(),
                style = BoraButtonStyle.Text,
                leadingIcon = CoreUiR.drawable.ic_edit,
            )
        } else {
            val nextId = state.nextExerciseId
            val action = when {
                state.heroPrimary == HeroAction.START && nextId != null && nextName != null -> HeroAction.START
                state.heroPrimary == HeroAction.CONTINUE && nextId != null && nextName != null -> HeroAction.CONTINUE
                state.heroPrimary == HeroAction.FINISH -> HeroAction.FINISH
                else -> HeroAction.ADD
            }
            when (action) {
                HeroAction.START -> BoraButton(
                    stringResource(R.string.today_hero_start, nextName.orEmpty()),
                    { actions.onOpenMachine(nextId!!) },
                    Modifier.fillMaxWidth(),
                )
                HeroAction.CONTINUE -> BoraButton(
                    stringResource(R.string.today_hero_continue, nextName.orEmpty()),
                    { actions.onOpenMachine(nextId!!) },
                    Modifier.fillMaxWidth(),
                )
                HeroAction.FINISH -> BoraButton(
                    stringResource(R.string.today_hero_finish),
                    actions.onDone,
                    Modifier.fillMaxWidth(),
                    leadingIcon = CoreUiR.drawable.ic_check,
                )
                HeroAction.ADD -> BoraButton(
                    stringResource(R.string.today_add_machine),
                    actions.onAddMachine,
                    Modifier.fillMaxWidth(),
                    leadingIcon = CoreUiR.drawable.ic_add,
                )
            }
            if (state.session != null && action != HeroAction.FINISH) {
                BoraButton(
                    text = stringResource(R.string.today_hero_finish),
                    onClick = actions.onDone,
                    modifier = Modifier.fillMaxWidth(),
                    style = BoraButtonStyle.Text,
                )
            }
        }
    }
}

/** One row of the routine card: picture, name, target and set dots; long press opens the row menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoutineExerciseRow(
    row: RoutineMachineUi,
    index: Int,
    lastIndex: Int,
    editing: Boolean,
    actions: TodayActions,
) {
    var menuOpen by rememberSaveable(row.machine.id) { mutableStateOf(false) }
    val current = row.highlighted && !editing
    val supporting = if (row.machine.kind == MachineKind.CARDIO) {
        row.cardioSummary?.let { summaryLabel(row.machine, it) }
    } else {
        targetText(row.target, row.machine.kind)
    }
    Box {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (current) Monolito.BrandSoft else androidx.compose.ui.graphics.Color.Transparent)
                .combinedClickable(
                    enabled = !editing,
                    role = Role.Button,
                    onClick = { actions.onOpenMachine(row.machine.id) },
                    onLongClick = { menuOpen = true },
                )
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val dim = if (row.done && !editing) 0.55f else 1f
            Row(Modifier.weight(1f).alpha(dim), verticalAlignment = Alignment.CenterVertically) {
                RowThumb(row.machine)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.machine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (supporting != null) {
                        Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            when {
                editing -> Row(verticalAlignment = Alignment.CenterVertically) {
                    MoveButtons(
                        canMoveUp = index > 0,
                        canMoveDown = index < lastIndex,
                        onUp = { actions.onMoveMachine(row.machine.id, true) },
                        onDown = { actions.onMoveMachine(row.machine.id, false) },
                    )
                    IconButton(onClick = { actions.onRemoveMachine(row.machine.id) }) {
                        Icon(
                            painterResource(CoreUiR.drawable.ic_close),
                            contentDescription = stringResource(R.string.today_remove_machine, row.machine.name),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                row.done -> DoneCheck(stringResource(R.string.today_machine_done))
                row.machine.kind != MachineKind.CARDIO -> SetDots(row.setCount, row.target.targetSets)
            }
        }
        DropdownMenu(expanded = menuOpen && !editing, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.today_menu_edit)) },
                onClick = { menuOpen = false; actions.onEditMachine(row.machine.id) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.today_menu_skip)) },
                onClick = { menuOpen = false; actions.onMenuSkip(row.machine.id) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.today_menu_remove)) },
                onClick = { menuOpen = false; actions.onRemoveMachine(row.machine.id) },
            )
        }
    }
}
