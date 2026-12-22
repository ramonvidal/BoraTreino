package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boratreino.core.model.MachineKind
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.MoveButtons
import com.boratreino.core.ui.summaryLabel
import com.boratreino.core.ui.targetText
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import com.boratreino.core.ui.R as CoreUiR

/** Today with an active routine: the hero, the exercise list, the quiet actions and the energy line. */
internal fun LazyListScope.routineToday(state: TodayUiState, routines: RoutineUi, actions: TodayActions) {
    val editing = state.editing
    item(key = "hero") { RoutineHero(state, routines, actions) }
    item(key = "list") {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SmallLabel(stringResource(R.string.today_exercises_title), Modifier.weight(1f))
                if (routines.activeId != null && !editing) {
                    QuietTextButton(
                        text = stringResource(R.string.today_edit_ficha),
                        onClick = actions.onStartEditing,
                        leadingIcon = CoreUiR.drawable.ic_edit,
                    )
                }
            }
            RoutineRows(routines.machines, editing, actions)
        }
    }
    if (routines.alsoThisSession.isNotEmpty() && !editing) {
        item(key = "also") { SectionTitle(stringResource(R.string.today_also_this_session)) }
        item(key = "also_rows") {
            AlsoRows(routines.alsoThisSession, actions)
        }
    }
    if (!editing) item(key = "quiet") { QuietActions(state.repeatOffer, actions) }
    energyLine(state.energy)
}

/** The hero of a routine: date, name, progress, the switcher and the one filled button (or the edit-mode controls). */
@OptIn(ExperimentalLayoutApi::class)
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
        if (editing) {
            RoutineSwitcher(routines, actions.onChooseRoutine, actions.onExtra)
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
            val action = heroPrimaryButton(state.heroPrimary, state.nextExerciseId, nextName, actions)
            // The routine switcher, "+ Add" and "Finish training" stay one tap away, quietly. With a long routine name
            // the items wrap to the next line instead of being squeezed into a column of letters.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                RoutineSwitcher(routines, actions.onChooseRoutine, actions.onExtra)
                // When the big button already adds an exercise there is no second "+ Add".
                if (action != HeroAction.ADD) {
                    QuietTextButton(
                        text = stringResource(R.string.today_add),
                        onClick = actions.onAddMachine,
                        leadingIcon = CoreUiR.drawable.ic_add,
                    )
                }
                if (state.session != null && action != HeroAction.FINISH) {
                    QuietTextButton(text = stringResource(R.string.today_hero_finish), onClick = actions.onDone)
                }
            }
        }
    }
}

/**
 * Draws the hero's one filled button for [wanted] and returns the action it really shows: Start and Continue fall
 * back to "Add exercise" without a next exercise to open.
 */
@Composable
private fun heroPrimaryButton(wanted: HeroAction, nextId: Long?, nextName: String?, actions: TodayActions): HeroAction {
    val action = when {
        (wanted == HeroAction.START || wanted == HeroAction.CONTINUE) && (nextId == null || nextName == null) -> HeroAction.ADD
        else -> wanted
    }
    val next = nextId ?: 0L
    when (action) {
        HeroAction.START -> HeroButton(
            stringResource(R.string.today_hero_start, nextName.orEmpty()),
            { actions.onOpenMachine(next) },
            trailingIcon = CoreUiR.drawable.ic_arrow_forward,
        )
        HeroAction.CONTINUE -> HeroButton(
            stringResource(R.string.today_hero_continue, nextName.orEmpty()),
            { actions.onOpenMachine(next) },
            trailingIcon = CoreUiR.drawable.ic_arrow_forward,
        )
        HeroAction.FINISH -> HeroButton(
            stringResource(R.string.today_hero_finish),
            actions.onDone,
            trailingIcon = CoreUiR.drawable.ic_check,
        )
        HeroAction.ADD -> HeroButton(
            stringResource(R.string.today_add_machine),
            actions.onAddMachine,
            trailingIcon = CoreUiR.drawable.ic_add,
        )
        HeroAction.ANOTHER -> HeroButton(
            stringResource(R.string.today_another),
            actions.onAnother,
            trailingIcon = CoreUiR.drawable.ic_add,
        )
    }
    return action
}

/**
 * The routine's rows: long press and drag reorders them for today (not in edit mode, where the arrows are used);
 * a long press released without moving opens the row menu.
 */
@Composable
private fun RoutineRows(rows: List<RoutineMachineUi>, editing: Boolean, actions: TodayActions) {
    var menuFor by rememberSaveable { mutableStateOf<Long?>(null) }
    val byId = rows.associateBy { it.machine.id }
    ReorderColumn(
        ids = rows.map { it.machine.id },
        enabled = !editing,
        onReorder = actions.onReorder,
        onHold = { menuFor = it },
        modifier = Modifier.fillMaxWidth(),
        optionsLabel = stringResource(R.string.today_row_options),
    ) { id, position, rowModifier ->
        val row = byId[id] ?: return@ReorderColumn
        RowDivider()
        RoutineExerciseRow(
            row, position, rows.lastIndex, editing, actions,
            menuOpen = menuFor == id && !editing,
            onDismissMenu = { menuFor = null },
            rowModifier = rowModifier,
        )
    }
}

/** The extras of the session ("Also this session"): tap opens the exercise, long press and drag reorders them for today. */
@Composable
private fun AlsoRows(rows: List<SessionMachineUi>, actions: TodayActions) {
    val byId = rows.associateBy { it.machine.id }
    ReorderColumn(
        ids = rows.map { it.machine.id },
        enabled = true,
        onReorder = actions.onReorder,
        // The extras have no row menu: a long press released in place does nothing.
        onHold = {},
        modifier = Modifier.fillMaxWidth(),
    ) { id, _, rowModifier ->
        val item = byId[id] ?: return@ReorderColumn
        RowDivider()
        PlainExerciseRow(
            machine = item.machine,
            supporting = item.summary?.let { summaryLabel(item.machine, it) },
            onClick = { actions.onOpenMachine(item.machine.id) },
            modifier = rowModifier,
        )
    }
}

/** One row of the routine card: number, name, target and the "n/3" count; the row menu opens from [menuOpen]. */
@Composable
private fun RoutineExerciseRow(
    row: RoutineMachineUi,
    index: Int,
    lastIndex: Int,
    editing: Boolean,
    actions: TodayActions,
    menuOpen: Boolean,
    onDismissMenu: () -> Unit,
    rowModifier: Modifier = Modifier,
) {
    val current = row.highlighted && !editing
    // A finished exercise is dimmed, not ticked.
    val dim = if (row.done && !editing) 0.45f else 1f
    Box {
        Row(
            Modifier.fillMaxWidth()
                // The long press belongs to the gesture of ReorderColumn (it opens the menu when the finger does not
                // move and swallows the release); rowModifier carries the TalkBack actions on this same node.
                .then(rowModifier)
                .clickable(
                    enabled = !editing,
                    role = Role.Button,
                    onClick = { actions.onOpenMachine(row.machine.id) },
                )
                .heightIn(min = 64.dp)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowTitle(row, index, current, Modifier.weight(1f).alpha(dim))
            Spacer(Modifier.width(8.dp))
            RowTrailing(row, index, lastIndex, editing, current, dim, actions)
        }
        RowMenu(row, expanded = menuOpen, onDismiss = onDismissMenu, actions = actions)
    }
}

/** The number, the name and the plan line of a routine row. */
@Composable
private fun RowTitle(row: RoutineMachineUi, index: Int, current: Boolean, modifier: Modifier) {
    val supporting = if (row.machine.kind == MachineKind.CARDIO) {
        row.cardioSummary?.let { summaryLabel(row.machine, it) }
    } else {
        targetText(row.target, row.machine.kind)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            "%02d".format(index + 1),
            modifier = Modifier.width(36.dp),
            fontFamily = Numbers,
            fontWeight = FontWeight.Medium,
            fontSize = 22.sp,
            color = if (current) Monolito.Brand else Monolito.Muted,
        )
        Column(Modifier.weight(1f)) {
            Text(row.machine.name, style = MaterialTheme.typography.titleMedium, fontSize = 17.sp)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = Monolito.Muted)
            }
        }
    }
}

/** The right end of a routine row: the edit controls, the "n/3" count, or a check for a done cardio row. */
@Composable
private fun RowTrailing(
    row: RoutineMachineUi,
    index: Int,
    lastIndex: Int,
    editing: Boolean,
    current: Boolean,
    dim: Float,
    actions: TodayActions,
) {
    val doneText = stringResource(R.string.today_machine_done)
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
        row.machine.kind != MachineKind.CARDIO -> SetCount(
            done = row.setCount,
            target = row.target.targetSets,
            modifier = Modifier.alpha(dim).semantics { if (row.done) contentDescription = doneText },
            color = if (current) Monolito.Brand else Monolito.Muted,
        )
        row.done -> Icon(
            painterResource(CoreUiR.drawable.ic_check),
            contentDescription = doneText,
            modifier = Modifier.alpha(dim).size(20.dp),
            tint = Monolito.Muted,
        )
    }
}

/** The long-press menu of a routine row. */
@Composable
private fun RowMenu(row: RoutineMachineUi, expanded: Boolean, onDismiss: () -> Unit, actions: TodayActions) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.today_menu_edit)) },
            onClick = { onDismiss(); actions.onEditMachine(row.machine.id) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.today_menu_skip)) },
            onClick = { onDismiss(); actions.onMenuSkip(row.machine.id) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.today_menu_remove)) },
            onClick = { onDismiss(); actions.onRemoveMachine(row.machine.id) },
        )
    }
}
