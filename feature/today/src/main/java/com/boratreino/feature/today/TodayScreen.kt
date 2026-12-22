package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.RepeatMode
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.ui.showUndo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

/** What the Today tab can ask for; `:app` and the graph decide where each goes. */
internal data class TodayActions(
    val onOpenMachine: (machineId: Long) -> Unit = {},
    val onAllMachines: () -> Unit = {},
    /** The empty state's "Set up in 3 steps": opens the first-run setup (wired in `:app`). */
    val onStartSetup: () -> Unit = {},
    val onAddMachine: () -> Unit = {},
    val onDone: () -> Unit = {},
    val onStartEditing: () -> Unit = {},
    val onFinishEditing: () -> Unit = {},
    val onMoveMachine: (machineId: Long, up: Boolean) -> Unit = { _, _ -> },
    val onRemoveMachine: (machineId: Long) -> Unit = {},
    /** A row was dragged: the new order of the list it belongs to (the routine rows or the extras), for today only. */
    val onReorder: (machineIds: List<Long>) -> Unit = {},
    /** The hero's "+ Another workout or class": starts a separate extra session and opens the picker. */
    val onAnother: () -> Unit = {},
    /** Opens the full editor of the active ficha (Edit sets and reps). */
    val onEditRoutine: () -> Unit = {},
    val onChooseRoutine: (RoutineChoice) -> Unit = {},
    /** The routine sheet's "Extra workout" switch: the active routine, flagged (or not) as not moving the rotation. */
    val onExtra: (Boolean) -> Unit = {},
    val onSkipMachine: (machineId: Long) -> Unit = {},
    val onSkipToday: () -> Unit = {},
    /** The row menu: opens the machine editor like the pencil. */
    val onEditMachine: (machineId: Long) -> Unit = {},
    /** The row menu's "Skip today": deletes the sets already logged (with Undo) or hides the machine. */
    val onMenuSkip: (machineId: Long) -> Unit = {},
    val onRemoveFromRoutine: () -> Unit = {},
    val onDismissSkip: () -> Unit = {},
    val onRepeatSame: () -> Unit = {},
    val onRepeatSuggested: () -> Unit = {},
    val summary: SummaryActions = SummaryActions(),
)

@Composable
internal fun TodayScreen(
    onOpenMachine: (Long) -> Unit,
    onAllMachines: () -> Unit,
    onEditRoutine: (Long) -> Unit,
    onEditMachine: (Long) -> Unit = {},
    onStartSetup: () -> Unit = {},
    viewModel: TodayViewModel = hiltViewModel(),
    orderViewModel: TodayOrderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Leaving the screen ends edit mode.
    DisposableEffect(viewModel) { onDispose { viewModel.finishEditing() } }
    TodayEvents(viewModel, snackbar)
    OrderEvents(orderViewModel, snackbar)

    val actions = TodayActions(
        onOpenMachine = onOpenMachine,
        onAllMachines = onAllMachines,
        onStartSetup = onStartSetup,
        onAddMachine = onAllMachines,
        onDone = viewModel::finish,
        onStartEditing = viewModel::startEditing,
        onFinishEditing = viewModel::finishEditing,
        onMoveMachine = viewModel::moveMachine,
        onRemoveMachine = viewModel::removeMachine,
        onReorder = { ids -> orderViewModel.reorder(state.routines, ids) },
        // Free first, then the picker: the picker reads the choice, so it adds nothing to the finished routine.
        onAnother = {
            scope.launch {
                if (state.session == null) viewModel.choose(RoutineChoice.Free).join()
                onAllMachines()
            }
        },
        onEditRoutine = {
            state.routines?.activeId?.let {
                viewModel.finishEditing()
                onEditRoutine(it)
            }
        },
        onChooseRoutine = viewModel::choose,
        onExtra = viewModel::setExtra,
        onSkipMachine = viewModel::askSkip,
        onSkipToday = viewModel::skipToday,
        onEditMachine = onEditMachine,
        onMenuSkip = viewModel::skipFromMenu,
        onRemoveFromRoutine = viewModel::removeFromRoutine,
        onDismissSkip = viewModel::dismissSkip,
        onRepeatSame = { viewModel.repeatLast(RepeatMode.SAME) },
        onRepeatSuggested = { viewModel.repeatLast(RepeatMode.SUGGESTED) },
        summary = SummaryActions(
            onShare = viewModel::shareSummary,
            onUpdateRoutine = viewModel::applyRoutineUpdate,
            onUndoRoutineUpdate = viewModel::undoRoutineUpdate,
            onNotFinished = viewModel::reopenFromSummary,
            onClose = viewModel::dismissSummary,
        ),
    )

    TodayContent(state = state, actions = actions, snackbarHostState = snackbar)
}

/** The Today view model's one-off events: snackbars with Undo, the share sheet and the failure message. */
@Composable
private fun TodayEvents(viewModel: TodayViewModel, snackbar: SnackbarHostState) {
    val resources = LocalContext.current.resources
    val undoLabel = stringResource(CoreUiR.string.undo)
    val failedText = stringResource(CoreUiR.string.error_generic)
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                // The summary sheet replaces the old Done snackbar; it opens from the state.
                is TodayEvent.Finished -> Unit
                is TodayEvent.Share -> launch {
                    // Drawing the picture is off the main thread; opening the share sheet is not.
                    val chooser = withContext(Dispatchers.IO) {
                        runCatching { shareChooser(context, event.summary) }.getOrNull()
                    }
                    val started = chooser != null && runCatching { context.startActivity(chooser) }.isSuccess
                    if (!started) viewModel.shareFailed()
                }
                is TodayEvent.Skipped -> launch {
                    val text = resources.getString(R.string.today_skipped, event.machine.name)
                    if (snackbar.showUndo(text, undoLabel)) viewModel.unskip(event.machine.id)
                }
                is TodayEvent.Discarded -> launch {
                    val text = resources.getString(R.string.today_menu_removed_today)
                    if (snackbar.showUndo(text, undoLabel)) viewModel.undoDiscard(event.machine.id, event.removed)
                }
                is TodayEvent.Removed -> launch {
                    val text = resources.getString(R.string.today_removed_from, event.routineName)
                    if (snackbar.showUndo(text, undoLabel)) viewModel.restoreItem(event.item)
                }
                is TodayEvent.Repeated -> launch {
                    val text = resources.getQuantityString(
                        R.plurals.today_repeated, event.outcome.machineCount, event.outcome.machineCount,
                    )
                    if (snackbar.showUndo(text, undoLabel)) viewModel.undoRepeat(event.outcome)
                }
                TodayEvent.Failed -> launch { snackbar.showSnackbar(failedText) }
            }
        }
    }
}

/** After a drag: "Order changed for today", with "Save to routine" when the routine's own rows moved. */
@Composable
private fun OrderEvents(orderViewModel: TodayOrderViewModel, snackbar: SnackbarHostState) {
    val failedText = stringResource(CoreUiR.string.error_generic)
    val saveOrderLabel = stringResource(R.string.today_save_order)
    val orderChangedText = stringResource(R.string.today_order_changed)
    LaunchedEffect(orderViewModel) {
        orderViewModel.events.collect { event ->
            when (event) {
                is OrderEvent.Changed -> launch {
                    val routineId = event.routineId
                    if (routineId == null) {
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(orderChangedText)
                    } else if (snackbar.showUndo(orderChangedText, saveOrderLabel)) {
                        orderViewModel.saveToRoutine(routineId, event.machineIds)
                    }
                }
                OrderEvent.Failed -> launch { snackbar.showSnackbar(failedText) }
            }
        }
    }
}

/** Drawn from its state alone, so screenshot tests can render it. */
@Composable
internal fun TodayContent(
    state: TodayUiState,
    actions: TodayActions,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (!state.loaded) return@Scaffold
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(innerPadding),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val session = state.session
            val routines = state.routines
            when {
                routines == null && session == null -> emptyToday(state, actions)
                routines == null && session != null -> freeSession(state, session, null, actions)
                routines != null && routines.activeName != null -> routineToday(state, routines, actions)
                routines != null && session != null -> freeSession(state, session, routines, actions)
                routines != null && routines.restDay -> restDay(state, routines, actions)
                routines != null -> freeSession(state, null, routines, actions)
            }
        }
    }

    state.skipDialog?.let { SkipMachineDialog(it, actions) }
    state.summary?.let { TodaySummarySheet(it.copy(mascotSex = state.mascotSex), actions.summary) }
}

/** "Wednesday, 11 November" in the phone's language; null without a date. */
@Composable
internal fun dateText(date: LocalDate?): String? {
    if (date == null) return null
    val locale = Locale.getDefault()
    return remember(date, locale) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
        date.format(DateTimeFormatter.ofPattern(pattern, locale))
    }
}
