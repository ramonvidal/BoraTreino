package com.boratreino.feature.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.SetSummary
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.label
import com.boratreino.core.ui.setLabel
import com.boratreino.core.ui.setSummaryText
import com.boratreino.core.ui.shortLabel
import com.boratreino.core.ui.targetText
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import com.boratreino.core.ui.R as CoreUiR
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The two tabs of the sheet. */
internal enum class SheetTab { SHEET, HISTORY }

/** What the sheet can do; every part is optional so screenshot tests only name what they check. */
internal data class RoutineSheetCallbacks(
    val onBack: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onOpenSession: (sessionId: Long) -> Unit = {},
)

@Composable
internal fun RoutineSheetScreen(
    onBack: () -> Unit,
    onEdit: (routineId: Long) -> Unit,
    onOpenSession: (sessionId: Long) -> Unit,
    viewModel: RoutineSheetViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A routine that was deleted (or never existed) has no sheet to show.
    LaunchedEffect(state.missing) { if (state.missing) onBack() }
    val routine = state.routine
    RoutineSheetContent(
        state = state,
        callbacks = RoutineSheetCallbacks(
            onBack = onBack,
            onEdit = { if (routine != null) onEdit(routine.id) },
            onOpenSession = onOpenSession,
        ),
        modifier = Modifier.fillMaxSize(),
    )
}

/**
 * The routine sheet, drawn from its state alone, so screenshot tests can render it: back and pencil,
 * the big name, a subtitle, and two chip tabs, Sheet (the exercises) and History (the sessions).
 * [initialTab] only lets screenshot tests start on a given tab.
 */
@Composable
internal fun RoutineSheetContent(
    state: RoutineSheetUiState,
    callbacks: RoutineSheetCallbacks,
    modifier: Modifier = Modifier,
    initialTab: SheetTab? = null,
) {
    var chosen by rememberSaveable { mutableStateOf((initialTab ?: SheetTab.SHEET).name) }
    val tab = SheetTab.valueOf(chosen)
    Column(modifier.background(Monolito.Page).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = callbacks.onBack) {
                Icon(
                    painter = painterResource(CoreUiR.drawable.ic_back),
                    contentDescription = stringResource(CoreUiR.string.back),
                )
            }
            Box(Modifier.weight(1f))
            IconButton(onClick = callbacks.onEdit, enabled = state.routine != null) {
                Icon(
                    painter = painterResource(CoreUiR.drawable.ic_edit),
                    contentDescription = stringResource(R.string.sheet_edit),
                )
            }
        }
        val routine = state.routine
        if (routine != null) {
            SheetHeader(state, routine.name, tab) { chosen = it.name }
            when (tab) {
                SheetTab.SHEET -> SheetTabList(state)
                SheetTab.HISTORY -> HistoryTabList(state, callbacks.onOpenSession)
            }
        }
    }
}

@Composable
private fun SheetHeader(state: RoutineSheetUiState, name: String, tab: SheetTab, onTab: (SheetTab) -> Unit) {
    val routine = checkNotNull(state.routine)
    val parts = buildList {
        add(scheduleLabel(routine.weekdays))
        if (tab == SheetTab.SHEET) {
            val count = state.exercises.size
            add(LocalContext.current.resources.getQuantityString(R.plurals.sheet_exercise_count, count, count))
            val last = state.lastDate
            if (last != null) add(stringResource(R.string.sheet_last_date, shortDateLabel(last, Locale.getDefault())))
        } else {
            val times = state.history.size
            add(LocalContext.current.resources.getQuantityString(R.plurals.sheet_done_times, times, times))
        }
    }
    Column(Modifier.padding(start = 24.dp, top = 6.dp, end = 24.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = Numbers,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                lineHeight = 44.sp,
                letterSpacing = (-0.02).em,
            ),
            color = Monolito.Ink,
        )
        Text(
            parts.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = Monolito.Muted,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetTab.values().forEach { option ->
                BoraChip(
                    label = stringResource(if (option == SheetTab.SHEET) R.string.sheet_tab_sheet else R.string.sheet_tab_history),
                    selected = tab == option,
                    onClick = { onTab(option) },
                    large = true,
                )
            }
        }
    }
}

/** The routine's schedule as the routines list shows it: "In rotation", or the weekdays. */
@Composable
internal fun scheduleLabel(weekdays: Set<DayOfWeek>): String {
    val rotation = stringResource(R.string.routines_schedule_rotation)
    if (weekdays.isEmpty()) return rotation
    val names = DayOfWeek.values().filter { it in weekdays }.map { it.shortLabel() }
    return names.joinToString(" · ")
}

/** "seg, 14 dez": the short weekday and the day and short month, without the dots some locales add. */
internal fun shortDateLabel(date: LocalDate, locale: Locale): String {
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.')
    val month = date.month.getDisplayName(TextStyle.SHORT, locale).trimEnd('.')
    return "$weekday, ${date.dayOfMonth} $month"
}

@Composable
private fun SheetTabList(state: RoutineSheetUiState) {
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, top = 8.dp, end = 24.dp, bottom = 24.dp),
    ) {
        if (state.exercises.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.sheet_empty_exercises),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Monolito.Muted,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
        items(state.exercises.size, key = { "e-" + state.exercises[it].item.machineId }) { index ->
            ExerciseRow(number = index + 1, exercise = state.exercises[index])
        }
        if (state.groupSets.isNotEmpty()) {
            item(key = "groups") { GroupSetsBlock(state.groupSets) }
        }
    }
}

@Composable
private fun ExerciseRow(number: Int, exercise: SheetExercise) {
    val machine = exercise.machine
    val target = if (machine.kind == MachineKind.CARDIO) null else targetText(exercise.item, machine.kind)
    val last = lastSetsText(exercise)
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                number.toString().padStart(2, '0'),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = Numbers, fontSize = 20.sp),
                color = Monolito.Muted,
                modifier = Modifier.width(30.dp),
            )
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        machine.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        color = Monolito.Ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (target != null) {
                        Text(target, style = MaterialTheme.typography.bodySmall, color = Monolito.Muted)
                    }
                }
                Text(
                    machine.muscleGroup.label(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Monolito.Muted,
                    modifier = Modifier.padding(top = 3.dp),
                )
                if (last != null) {
                    Text(
                        stringResource(R.string.sheet_last_sets, last),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Numbers),
                        color = Monolito.Ink,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = Monolito.Line)
    }
}

/** Last time's sets as "125 kg × 10 · 125 kg × 8"; cardio reads as its totals; null when never done. */
@Composable
private fun lastSetsText(exercise: SheetExercise): String? {
    if (exercise.lastSets.isEmpty()) return null
    val machine = exercise.machine
    if (machine.kind == MachineKind.CARDIO) {
        val summary = SetSummary.of(exercise.lastSets) ?: return null
        return setSummaryText(summary)
    }
    val labels = exercise.lastSets.map { setLabel(machine, it) }
    return labels.joinToString(" · ")
}

@Composable
private fun GroupSetsBlock(groups: List<Pair<MuscleGroup, Int>>) {
    val widest = groups.maxOf { it.second }.coerceAtLeast(1)
    val resources = LocalContext.current.resources
    Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.sheet_sets_by_group).uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.08.em),
            color = Monolito.Muted,
        )
        groups.forEach { (group, sets) ->
            val fraction = (sets.toFloat() / widest * BAR_TOP_FRACTION).coerceIn(0f, 1f)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(group.label(), style = MaterialTheme.typography.bodyMedium, color = Monolito.Ink, modifier = Modifier.width(76.dp))
                Box(Modifier.weight(1f).height(8.dp).background(Monolito.Tile, RoundedCornerShape(4.dp))) {
                    Box(Modifier.fillMaxWidth(fraction).height(8.dp).background(Monolito.Brand, RoundedCornerShape(4.dp)))
                }
                Text(
                    resources.getQuantityString(R.plurals.sheet_sets_count, sets, sets),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = Numbers),
                    color = Monolito.Ink,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(72.dp),
                )
            }
        }
    }
}

/** The longest bar fills this much of the track, as in the prototype. */
private const val BAR_TOP_FRACTION = 0.84f

@Composable
private fun HistoryTabList(state: RoutineSheetUiState, onOpenSession: (Long) -> Unit) {
    if (state.history.isEmpty()) {
        Text(
            stringResource(R.string.sheet_history_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = Monolito.Muted,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, top = 4.dp, end = 24.dp, bottom = 24.dp),
    ) {
        items(state.history, key = { "h-" + it.sessionId }) { block ->
            HistoryBlock(block, onClick = { onOpenSession(block.sessionId) })
        }
    }
}

@Composable
private fun HistoryBlock(block: SheetHistoryBlock, onClick: () -> Unit) {
    val resources = LocalContext.current.resources
    val tonnes = block.tonnes?.let { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1; minimumFractionDigits = 1 }.format(it) }
    val meta = buildList {
        block.minutes?.let { add(stringResource(R.string.sheet_minutes, it)) }
        if (block.setCount > 0) add(resources.getQuantityString(R.plurals.sheet_sets_count, block.setCount, block.setCount))
        if (tonnes != null) add(stringResource(R.string.sheet_tonnes, tonnes))
    }.joinToString(" · ")
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    shortDateLabel(block.date, Locale.getDefault()),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = Numbers, fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    color = Monolito.Ink,
                )
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = Monolito.Muted,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
            block.machines.forEach { entry -> HistoryMachineLine(entry) }
        }
        HorizontalDivider(color = Monolito.Line)
    }
}

@Composable
private fun HistoryMachineLine(entry: SheetHistoryMachine) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(entry.machine.name, style = MaterialTheme.typography.bodyMedium, color = Monolito.Ink, modifier = Modifier.weight(1f))
        Text(
            historySetsText(entry),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = Numbers),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.2f),
        )
    }
}

/** The machine's sets of the session, each record set in the brand colour, the rest muted. */
@Composable
private fun historySetsText(entry: SheetHistoryMachine): AnnotatedString {
    val machine = entry.machine
    if (machine.kind == MachineKind.CARDIO) {
        val summary = SetSummary.of(entry.sets)
        val text = if (summary == null) "-" else setSummaryText(summary)
        val record = entry.sets.any { it.id in entry.recordSetIds }
        return buildAnnotatedString { withStyle(SpanStyle(color = if (record) Monolito.Brand else Monolito.Muted)) { append(text) } }
    }
    val labels = entry.sets.map { setLabel(machine, it) }
    return buildSetsText(labels, entry.sets, entry.recordSetIds, Monolito.Brand, Monolito.Muted)
}

/** Joins [labels] with " · ", colouring each by whether its set (same index in [sets]) is in [recordIds]. */
internal fun buildSetsText(
    labels: List<String>,
    sets: List<WorkoutSet>,
    recordIds: Set<Long>,
    recordColor: Color,
    normalColor: Color,
): AnnotatedString = buildAnnotatedString {
    labels.forEachIndexed { index, label ->
        if (index > 0) withStyle(SpanStyle(color = normalColor)) { append(" · ") }
        val record = sets.getOrNull(index)?.id?.let { it in recordIds } == true
        withStyle(SpanStyle(color = if (record) recordColor else normalColor)) { append(label) }
    }
}
