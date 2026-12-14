package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.boratreino.core.ui.summaryLabel
import com.boratreino.core.ui.draftText
import com.boratreino.core.ui.setLabel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.CardioRules
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.SetType
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.setTypeLabel
import androidx.compose.runtime.mutableStateOf
import com.boratreino.core.ui.suggestionText
import com.boratreino.core.ui.targetText
import com.boratreino.core.model.Suggestion
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

/** Setup note, "Last: ..." and target as muted lines, then the tappable "Try 125 kg" chip. */
@Composable
internal fun InfoChips(machine: Machine, state: MachineUiState, onApplySuggestion: () -> Unit) {
    val last = state.lastTime
    val lastAt = state.lastTimeAt
    val dateFormat = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).withZone(ZoneId.systemDefault()) }
    val note = machine.setupNote?.takeIf { it.isNotBlank() }
    val lastText = if (last == null) {
        stringResource(R.string.today_first_time)
    } else if (lastAt == null) {
        stringResource(R.string.machine_last, summaryLabel(machine, last))
    } else {
        stringResource(R.string.machine_last_on, summaryLabel(machine, last), dateFormat.format(lastAt))
    }
    // Cardio has no sets x reps target: one entry is the whole exercise.
    val targetLine = state.target?.takeIf { machine.kind != MachineKind.CARDIO }?.let {
        stringResource(R.string.today_target, targetText(it, machine.kind))
    }
    // Each part is its own muted line (and its own node).
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        listOfNotNull(note, lastText, targetLine).forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Monolito.Muted)
        }
    }
    state.suggestion?.let { suggestion ->
        BoraChip(label = suggestionText(suggestion), selected = true, onClick = onApplySuggestion)
    }
    if (state.suggestion is Suggestion.Down) {
        Text(
            stringResource(R.string.today_missed_twice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Text for one logged set, by machine kind. */
@Composable
private fun setValueText(machine: Machine, set: WorkoutSet): String =
    if (machine.kind == MachineKind.CARDIO) {
        val d = CardioRules.toDraft(set)
        cardioRowText(d)
    } else {
        setLabel(machine, set)
    }

/** What one block of the grid shows. */
private enum class BlockState { LOGGED, CURRENT, UPCOMING }

private data class SetBlock(
    val key: Any,
    val state: BlockState,
    val label: String,
    val value: String,
    val before: String?,
    val set: WorkoutSet? = null,
    val typeNote: String? = null,
    val record: Boolean = false,
)

private fun SetType.hasNote(): Boolean = this == SetType.DROP || this == SetType.FAILURE

private fun MachineUiState.logsWarmup(): Boolean = logType == SetType.WARMUP || (logType == SetType.NORMAL && warmupOn)

/** Planned working sets after the current one: programmed minus logged working sets (warm-ups excluded) minus the current. */
private fun MachineUiState.upcomingSets(): Int =
    if (programmedSets == null) 0 else (programmedSets - sets.count { it.type != SetType.WARMUP } - 1).coerceAtLeast(0)

/** The blocks in order: logged sets, the one about to be logged, then the planned sets still to come. */
@Composable
private fun setBlocks(machine: Machine, state: MachineUiState): List<SetBlock> {
    val sets = state.sets
    val previous = state.lastTimeSets
    val beforeTexts = (0..sets.size + (state.programmedSets ?: 0)).map { i ->
        previous.getOrNull(i)?.let { stringResource(R.string.machine_set_before, setValueText(machine, it)) }
    }
    val nextText = if (machine.kind == MachineKind.CARDIO) cardioRowText(state.cardio) else draftText(machine, currentDraft(state))
    val nextLabel = if (state.logsWarmup()) setTypeLabel(SetType.WARMUP) else stringResource(R.string.machine_set_number, sets.size + 1)
    val recordId = if (state.record != null) sets.lastOrNull()?.id else null
    val blocks = ArrayList<SetBlock>()
    sets.forEachIndexed { index, set ->
        val number = stringResource(R.string.machine_set_number, index + 1)
        val label = if (set.type == SetType.WARMUP) setTypeLabel(set.type) else number
        val note = if (set.type.hasNote()) setTypeLabel(set.type) else null
        blocks += SetBlock(set.id, BlockState.LOGGED, label, setValueText(machine, set), beforeTexts[index], set, note, set.id == recordId)
    }
    val showCurrent = !state.exerciseComplete || state.extraSet
    if (showCurrent) blocks += SetBlock("current", BlockState.CURRENT, nextLabel, nextText, beforeTexts[sets.size])
    val upcoming = if (showCurrent) state.upcomingSets() else 0
    for (n in 1..upcoming) {
        val index = sets.size + n
        val label = stringResource(R.string.machine_set_number, index + 1)
        blocks += SetBlock("upcoming$n", BlockState.UPCOMING, label, UPCOMING_VALUE, beforeTexts[index])
    }
    return blocks
}

/**
 * The set blocks: one per set of this session (tap = edit), then the block about to be logged
 * (the stepper values) and one empty outline per programmed set still to come. 3 per row, 2 on
 * narrow screens or at large font scales. Blocks added after the first composition slide in and
 * flash the accent tint.
 */
@Composable
internal fun SetTable(
    machine: Machine,
    state: MachineUiState,
    onOpenSet: (WorkoutSet) -> Unit,
    onDeleteSet: (WorkoutSet) -> Unit,
) {
    val sets = state.sets
    val blocks = setBlocks(machine, state)
    val initialIds = remember { sets.map { it.id }.toSet() }
    val narrow = LocalDensity.current.fontScale >= LARGE_FONT_SCALE || LocalConfiguration.current.screenWidthDp < NARROW_WIDTH_DP
    val perRow = if (narrow) 2 else 3
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { block ->
                    key(block.key) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            SetBlockCell(block, fresh = block.set != null && block.set.id !in initialIds, onOpenSet, onDeleteSet)
                        }
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SetBlockCell(
    block: SetBlock,
    fresh: Boolean,
    onOpenSet: (WorkoutSet) -> Unit,
    onDeleteSet: (WorkoutSet) -> Unit,
) {
    val visible = remember { MutableTransitionState(!fresh) }
    LaunchedEffect(Unit) { visible.targetState = true }
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(200)) + expandVertically(tween(200)) + slideInVertically(tween(200)) { it / 2 },
    ) {
        val flash = remember { Animatable(if (fresh) 1f else 0f) }
        LaunchedEffect(Unit) { if (fresh) flash.animateTo(0f, tween(600)) }
        val tint = MaterialTheme.colorScheme.primaryContainer
        var menuOpen by remember { mutableStateOf(false) }
        val fill = block.state.fill()
        val borderColor = block.state.borderColor()
        val set = block.set
        val editLabel = stringResource(R.string.today_edit_set)
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize()
                    .clip(SetBlockShape)
                    .background(fill)
                    .drawBehind { drawRect(tint.copy(alpha = 0.18f * flash.value)) }
                    .let { if (borderColor != null) it.border(BLOCK_BORDER, borderColor, SetBlockShape) else it }
                    .heightIn(min = 64.dp)
                    .let {
                        if (set != null) {
                            it.combinedClickable(onClickLabel = editLabel, onClick = { onOpenSet(set) }, onLongClick = { menuOpen = true })
                        } else {
                            it.semantics(mergeDescendants = true) {}
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(block.label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium, color = Monolito.Muted)
                    if (block.state == BlockState.LOGGED) {
                        Spacer(Modifier.weight(1f))
                        if (block.record) {
                            Icon(
                                painterResource(CoreUiR.drawable.ic_emoji_events),
                                contentDescription = stringResource(R.string.machine_record_mark),
                                modifier = Modifier.padding(end = 4.dp).size(16.dp).recordScaleIn(),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Icon(painterResource(CoreUiR.drawable.ic_check), contentDescription = null, modifier = Modifier.size(16.dp), tint = Monolito.Brand)
                    }
                }
                Text(
                    block.value,
                    fontFamily = Numbers,
                    fontWeight = FontWeight.Medium,
                    fontSize = 18.sp,
                    color = if (block.state == BlockState.UPCOMING) Monolito.Muted else Monolito.Ink,
                )
                block.typeNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                block.before?.let { Text(it, fontSize = 12.sp, color = Monolito.Muted) }
            }
            if (set != null) SetMenu(menuOpen, { menuOpen = false }, { onOpenSet(set) }, { onDeleteSet(set) })
        }
    }
}

@Composable
private fun SetMenu(expanded: Boolean, onDismiss: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.machine_menu_edit)) },
            onClick = {
                onDismiss()
                onEdit()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.today_delete)) },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}

private fun BlockState.fill(): Color = when (this) {
    BlockState.LOGGED -> Monolito.Card
    BlockState.CURRENT -> Monolito.BrandSoft
    BlockState.UPCOMING -> Color.Transparent
}

private fun BlockState.borderColor(): Color? = when (this) {
    BlockState.LOGGED -> null
    BlockState.CURRENT -> Monolito.Brand
    BlockState.UPCOMING -> Monolito.Outline
}

private val SetBlockShape = RoundedCornerShape(14.dp)
private val BLOCK_BORDER = 1.5.dp
/** An em dash: the set is planned but not reached yet. */
private const val UPCOMING_VALUE = "\u2014"
private const val LARGE_FONT_SCALE = 1.5f
private const val NARROW_WIDTH_DP = 360
