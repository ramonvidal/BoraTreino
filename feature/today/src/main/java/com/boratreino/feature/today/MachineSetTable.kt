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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.CardioRules
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.SetType
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.ui.BoraCard
import com.boratreino.core.ui.BoraChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import com.boratreino.core.ui.setTypeLabel
import androidx.compose.runtime.mutableStateOf
import com.boratreino.core.ui.suggestionText
import com.boratreino.core.ui.targetText
import com.boratreino.core.model.Suggestion
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

/** Setup note, "Last: ..." and the tappable "Try 125 kg" as one wrapping row of chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InfoChips(machine: Machine, state: MachineUiState, onApplySuggestion: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!machine.setupNote.isNullOrBlank()) InfoChip(machine.setupNote!!)
        val last = state.lastTime
        val lastAt = state.lastTimeAt
        val dateFormat = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).withZone(ZoneId.systemDefault()) }
        InfoChip(
            if (last == null) {
                stringResource(R.string.today_first_time)
            } else if (lastAt == null) {
                stringResource(R.string.machine_last, summaryLabel(machine, last))
            } else {
                stringResource(R.string.machine_last_on, summaryLabel(machine, last), dateFormat.format(lastAt))
            },
            muted = true,
        )
        // Cardio has no sets x reps target: one entry is the whole exercise.
        state.target?.takeIf { machine.kind != MachineKind.CARDIO }?.let {
            InfoChip(stringResource(R.string.today_target, targetText(it, machine.kind)), muted = true)
        }
        state.suggestion?.let { suggestion ->
            BoraChip(label = suggestionText(suggestion), selected = true, onClick = onApplySuggestion)
        }
    }
    if (state.suggestion is Suggestion.Down) {
        Text(
            stringResource(R.string.today_missed_twice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A read-only pill: sand tile, Ink text (or muted text). */
@Composable
private fun InfoChip(text: String, muted: Boolean = false) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            text,
            modifier = Modifier.heightIn(min = 24.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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

/**
 * Set | Previous | Today. One row per set of this session (tap = edit), then one muted "next"
 * row showing the stepper values about to be logged. Rows added after the first composition
 * slide in and flash the accent tint.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SetTable(
    machine: Machine,
    state: MachineUiState,
    onOpenSet: (WorkoutSet) -> Unit,
    onDeleteSet: (WorkoutSet) -> Unit,
) {
    val sets = state.sets
    val isCardio = machine.kind == MachineKind.CARDIO
    val none = stringResource(R.string.machine_no_previous)
    val previous = state.lastTimeSets
    val previousTexts = (0..sets.size).map { i -> previous.getOrNull(i)?.let { setValueText(machine, it) } ?: none }
    val todayTexts = sets.map { setValueText(machine, it) }
    val nextText = if (isCardio) {
        cardioRowText(state.cardio)
    } else {
        draftText(machine, currentDraft(state))
    }
    val initialIds = remember { sets.map { it.id }.toSet() }
    val recordId = if (state.record != null) sets.lastOrNull()?.id else null
    BoraCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TableCell(stringResource(R.string.machine_col_set), Modifier.weight(0.4f), header = true)
                TableCell(stringResource(R.string.machine_col_previous), Modifier.weight(1.2f), header = true)
                TableCell(stringResource(R.string.machine_col_today), Modifier.weight(1.3f), header = true)
            }
            sets.forEachIndexed { index, set ->
                key(set.id) {
                    val fresh = set.id !in initialIds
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
                        Box {
                        Row(
                            Modifier.fillMaxWidth()
                                .drawBehind { drawRect(tint.copy(alpha = 0.18f * flash.value)) }
                                .heightIn(min = 52.dp)
                                .combinedClickable(
                                    onClickLabel = stringResource(R.string.today_edit_set),
                                    onClick = { onOpenSet(set) },
                                    onLongClick = { menuOpen = true },
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TableCell("${index + 1}", Modifier.weight(0.4f))
                            TableCell(previousTexts[index], Modifier.weight(1.2f))
                            Row(Modifier.weight(1.3f), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f, fill = false)) {
                                    Text(
                                        todayTexts[index],
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (set.type != SetType.NORMAL) {
                                        Text(
                                            setTypeLabel(set.type),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Icon(
                                    painterResource(CoreUiR.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.padding(start = 6.dp).size(16.dp),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                if (set.id == recordId) {
                                    Icon(
                                        painterResource(CoreUiR.drawable.ic_emoji_events),
                                        contentDescription = stringResource(R.string.machine_record_mark),
                                        modifier = Modifier.padding(start = 4.dp).size(18.dp).recordScaleIn(),
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.machine_menu_edit)) },
                                onClick = {
                                    menuOpen = false
                                    onOpenSet(set)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.today_delete)) },
                                onClick = {
                                    menuOpen = false
                                    onDeleteSet(set)
                                },
                            )
                        }
                        }
                    }
                }
            }
            // The set about to be logged (none while the complete panel is up).
            if (!state.exerciseComplete || state.extraSet) Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TableCell("${sets.size + 1}", Modifier.weight(0.4f))
                TableCell(previousTexts[sets.size], Modifier.weight(1.2f))
                Text(
                    nextText,
                    modifier = Modifier.weight(1.3f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
    }
}

@Composable
private fun TableCell(text: String, modifier: Modifier, header: Boolean = false) {
    Text(
        text,
        modifier = modifier,
        style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
