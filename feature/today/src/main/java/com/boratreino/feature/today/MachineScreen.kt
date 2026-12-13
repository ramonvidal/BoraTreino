package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.boratreino.core.ui.weightLabel
import com.boratreino.core.ui.amountLabel
import com.boratreino.core.ui.showUndo
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.CardioField
import com.boratreino.core.model.CardioRules
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.SetType
import com.boratreino.core.model.WorkoutSet
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import com.boratreino.core.ui.EmptyState
import com.boratreino.core.ui.ExercisePreviewDialog
import com.boratreino.core.ui.MachineThumb
import com.boratreino.core.model.ExerciseImages
import androidx.compose.runtime.mutableStateOf
import com.boratreino.core.ui.NumberPadDialog
import com.boratreino.core.ui.recordText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.boratreino.core.ui.R as CoreUiR

/** What the machine screen can ask for. */
internal data class MachineActions(
    val onBack: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onStepWeight: (up: Boolean) -> Unit = {},
    val onStepReps: (up: Boolean) -> Unit = {},
    val onStepSeconds: (up: Boolean) -> Unit = {},
    val onStepMetres: (up: Boolean) -> Unit = {},
    val onOpenPad: (PadTarget) -> Unit = {},
    val onOpenCardioPad: (CardioField) -> Unit = {},
    val onOpenEditorCardioPad: (CardioField) -> Unit = {},
    val onConfirmPad: (String) -> Unit = {},
    val onDismissPad: () -> Unit = {},
    val onLogSet: () -> Unit = {},
    val onSameAgain: () -> Unit = {},
    val onToggleWarmup: () -> Unit = {},
    val onSetType: (SetType) -> Unit = {},
    val onApplySuggestion: () -> Unit = {},
    val onOpenWarmups: () -> Unit = {},
    val onCloseWarmups: () -> Unit = {},
    val onLogWarmups: () -> Unit = {},
    val onEditorType: (SetType) -> Unit = {},
    val onOpenSet: (WorkoutSet) -> Unit = {},
    val onStepEditorWeight: (up: Boolean) -> Unit = {},
    val onStepEditorReps: (up: Boolean) -> Unit = {},
    val onStepEditorSeconds: (up: Boolean) -> Unit = {},
    val onStepEditorMetres: (up: Boolean) -> Unit = {},
    val onSaveEditor: () -> Unit = {},
    val onDeleteEditor: () -> Unit = {},
    val onDeleteSet: (WorkoutSet) -> Unit = {},
    val onOpenNext: (machineId: Long) -> Unit = {},
    val onExtraSet: () -> Unit = {},
    val onDismissEditor: () -> Unit = {},
    val onSkipRest: () -> Unit = {},
    val onExtendRest: () -> Unit = {},
    val onStepMinutes: (up: Boolean) -> Unit = {},
    val onStepCalories: (up: Boolean) -> Unit = {},
    val onStepDistance: (up: Boolean) -> Unit = {},
    val onStepIntensity: (up: Boolean) -> Unit = {},
    val onShowDistance: () -> Unit = {},
    val onLogCardio: () -> Unit = {},
    val onCardioSameAgain: () -> Unit = {},
    val onOpenCardioSet: (WorkoutSet) -> Unit = {},
    val onStepEditorMinutes: (up: Boolean) -> Unit = {},
    val onStepEditorCalories: (up: Boolean) -> Unit = {},
    val onStepEditorDistance: (up: Boolean) -> Unit = {},
    val onStepEditorIntensity: (up: Boolean) -> Unit = {},
    val onSaveCardioEditor: () -> Unit = {},
    val onDeleteCardioEditor: () -> Unit = {},
    val onDismissCardioEditor: () -> Unit = {},
)

@Composable
internal fun MachineScreen(
    onBack: () -> Unit,
    onEdit: (machineId: Long) -> Unit,
    onRoutineFinished: () -> Unit = onBack,
    onOpenMachine: (machineId: Long) -> Unit = {},
    viewModel: MachineViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current
    val removedText = stringResource(R.string.today_set_removed)
    val undoLabel = stringResource(CoreUiR.string.undo)
    val failedText = stringResource(CoreUiR.string.error_generic)
    val resources = LocalContext.current.resources

    LaunchedEffect(viewModel) {
        viewModel.restFinished.collect {
            // Rest is over: the same three ticks as a record, so it is felt in a pocket.
            repeat(3) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                delay(140)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                // Only sent once the repository write has finished.
                is MachineEvent.Logged -> launch {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (event.record != null) {
                        // A record buzzes three times, so it can be told from a normal set without looking.
                        repeat(2) {
                            delay(140)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                }
                is MachineEvent.SetRemoved -> launch {
                    if (snackbar.showUndo(removedText, undoLabel)) viewModel.restoreSets(event.removed)
                }
                is MachineEvent.WarmupsLogged -> launch {
                    val count = event.outcome.setIds.size
                    val text = resources.getQuantityString(R.plurals.today_warmups_logged, count, count)
                    if (snackbar.showUndo(text, undoLabel)) viewModel.undoWarmups(event.outcome)
                }
                MachineEvent.RoutineFinished -> onRoutineFinished()
                MachineEvent.Failed -> launch { snackbar.showSnackbar(failedText) }
            }
        }
    }

    MachineContent(
        state = state,
        actions = MachineActions(
            onBack = onBack,
            onEdit = { state.machine?.let { onEdit(it.id) } },
            onStepWeight = viewModel::stepWeight,
            onStepReps = viewModel::stepReps,
            onStepSeconds = viewModel::stepSeconds,
            onStepMetres = viewModel::stepMetres,
            onOpenPad = viewModel::openPad,
            onOpenCardioPad = { viewModel.openCardioPad(it) },
            onOpenEditorCardioPad = { viewModel.openCardioPad(it, inEditor = true) },
            onConfirmPad = viewModel::confirmPad,
            onDismissPad = viewModel::dismissPad,
            onLogSet = viewModel::logSet,
            onSameAgain = viewModel::logSameAgain,
            onToggleWarmup = viewModel::toggleWarmup,
            onSetType = viewModel::setLogType,
            onApplySuggestion = viewModel::applySuggestion,
            onOpenWarmups = viewModel::openWarmups,
            onCloseWarmups = viewModel::closeWarmups,
            onLogWarmups = viewModel::logWarmups,
            onEditorType = viewModel::setEditorType,
            onOpenSet = viewModel::openSet,
            onStepEditorWeight = viewModel::stepEditorWeight,
            onStepEditorReps = viewModel::stepEditorReps,
            onStepEditorSeconds = viewModel::stepEditorSeconds,
            onStepEditorMetres = viewModel::stepEditorMetres,
            onSaveEditor = viewModel::saveEditor,
            onDeleteEditor = viewModel::deleteEditor,
            onDeleteSet = viewModel::deleteSet,
            onOpenNext = onOpenMachine,
            onExtraSet = viewModel::showExtraSet,
            onDismissEditor = viewModel::closeEditor,
            onSkipRest = viewModel::skipRest,
            onExtendRest = viewModel::extendRest,
            onStepMinutes = viewModel::stepMinutes,
            onStepCalories = viewModel::stepCalories,
            onStepDistance = viewModel::stepDistance,
            onStepIntensity = viewModel::stepIntensity,
            onShowDistance = viewModel::showDistance,
            onLogCardio = viewModel::logCardio,
            onCardioSameAgain = viewModel::logCardioSameAgain,
            onOpenCardioSet = viewModel::openCardioSet,
            onStepEditorMinutes = viewModel::stepEditorMinutes,
            onStepEditorCalories = viewModel::stepEditorCalories,
            onStepEditorDistance = viewModel::stepEditorDistance,
            onStepEditorIntensity = viewModel::stepEditorIntensity,
            onSaveCardioEditor = viewModel::saveCardioEditor,
            onDeleteCardioEditor = viewModel::deleteCardioEditor,
            onDismissCardioEditor = viewModel::closeCardioEditor,
        ),
        snackbarHostState = snackbar,
    )
}

/** Drawn from its state alone, so screenshot tests can render it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MachineContent(
    state: MachineUiState,
    actions: MachineActions,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val machine = state.machine
    val isCardio = machine?.kind == MachineKind.CARDIO
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ExerciseHeader(state, actions) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.loaded && machine != null) {
                when {
                    state.exerciseComplete && !state.extraSet -> CompletePanel(state, actions)
                    isCardio -> CardioLogPanel(state, actions)
                    else -> LogPanel(machine, state, actions)
                }
            }
        },
    ) { innerPadding ->
        when {
            !state.loaded -> Unit
            machine == null -> EmptyState(
                title = stringResource(R.string.today_machine_not_found),
                modifier = Modifier.padding(innerPadding),
            )
            else -> {
                val scroll = rememberScrollState()
                var shownCount by remember { mutableIntStateOf(state.sets.size) }
                LaunchedEffect(state.sets.size) {
                    // A newly logged set: bring its row (and the next one) into view.
                    if (state.sets.size > shownCount) scroll.animateScrollTo(Int.MAX_VALUE)
                    shownCount = state.sets.size
                }
                Column(
                    Modifier.fillMaxSize().padding(innerPadding).verticalScroll(scroll).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InfoChips(machine, state, actions.onApplySuggestion)
                    state.record?.let { RecordCard(recordText(it)) }
                    SetTable(machine, state, if (isCardio) actions.onOpenCardioSet else actions.onOpenSet, actions.onDeleteSet)
                }
            }
        }
    }

    val editor = state.editor
    if (machine != null && editor != null) {
        EditSetSheet(machine, editor, actions)
    }
    val cardioEditor = state.cardioEditor
    if (machine != null && cardioEditor != null) {
        EditCardioSheet(cardioEditor, actions)
    }
    if (machine != null && state.warmupDialog && state.warmupPlan.isNotEmpty()) {
        WarmupDialog(machine, state.warmupPlan, actions)
    }
    val pad = state.pad
    if (machine != null && pad != null) {
        val field = pad.field
        val title = if (field != null) cardioFieldLabel(field) else when (pad.target) {
            PadTarget.WEIGHT, PadTarget.EDIT_WEIGHT -> weightLabel(machine)
            PadTarget.REPS, PadTarget.EDIT_REPS -> stringResource(R.string.today_reps)
            PadTarget.SECONDS, PadTarget.EDIT_SECONDS, PadTarget.DISTANCE, PadTarget.EDIT_DISTANCE -> amountLabel(machine)
            PadTarget.CARDIO, PadTarget.EDIT_CARDIO -> ""
        }
        NumberPadDialog(
            title = title,
            initial = pad.initial,
            allowDecimal = if (field != null) {
                CardioRules.allowsDecimal(field)
            } else {
                pad.target == PadTarget.WEIGHT || pad.target == PadTarget.EDIT_WEIGHT
            },
            onConfirm = actions.onConfirmPad,
            onDismiss = actions.onDismissPad,
        )
    }
}

/** Back, picture, name with "Set 3 of 3" and the set dots, and the edit pencil. */
@Composable
private fun ExerciseHeader(state: MachineUiState, actions: MachineActions) {
    val machine = state.machine
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(onClick = actions.onBack) {
            Icon(painterResource(CoreUiR.drawable.ic_back), stringResource(CoreUiR.string.back))
        }
        if (machine != null) {
            var preview by remember { mutableStateOf(false) }
            val hasPicture = ExerciseImages.slugFor(machine.name, machine.libraryId) != null
            MachineThumb(machine, size = 48.dp, onClick = if (hasPicture) ({ preview = true }) else null)
            if (preview) ExercisePreviewDialog(machine, onDismiss = { preview = false })
            Column(Modifier.weight(1f)) {
                Text(
                    machine.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.loaded) {
                    val programmed = state.programmedSets
                    val number = state.doneSets + 1
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (programmed != null && !state.exerciseComplete) {
                                stringResource(R.string.machine_set_of, number, programmed)
                            } else {
                                stringResource(R.string.machine_set_number, number)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (programmed != null && programmed in 1..MAX_DOTS) SetDots(done = minOf(state.doneSets, programmed), total = programmed)
                    }
                }
            }
            IconButton(onClick = actions.onEdit) {
                Icon(painterResource(CoreUiR.drawable.ic_edit), stringResource(R.string.today_edit_machine))
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

private const val MAX_DOTS = 8

/** One dot per programmed set: green when done, sand when not. */
@Composable
private fun SetDots(done: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            val dot by animateColorAsState(
                if (i < done) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                tween(150),
                label = "setDot",
            )
            Box(Modifier.size(10.dp).background(dot, CircleShape))
        }
    }
}
