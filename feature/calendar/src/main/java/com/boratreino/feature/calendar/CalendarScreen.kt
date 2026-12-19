package com.boratreino.feature.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boratreino.core.model.ScheduleMode
import com.boratreino.core.ui.showUndo
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.launch
import com.boratreino.core.ui.R as CoreUiR

/** What the Calendar tab can ask for. */
internal data class CalendarActions(
    val onOpenGoal: () -> Unit = {},
    val onStepGoal: (up: Boolean) -> Unit = {},
    val onSaveGoal: () -> Unit = {},
    val onDismissGoal: () -> Unit = {},
    val onPreviousMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
    val onSelectDay: (LocalDate) -> Unit = {},
    val onEditSession: (sessionId: Long) -> Unit = {},
    /** Opens the exercise's progress (through :app). */
    val onOpenMachine: (machineId: Long) -> Unit = {},
    val onDeleteSession: (sessionId: Long) -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onAddTraining: () -> Unit = {},
    val onOpenPlanChooser: () -> Unit = {},
    val onDismissPlanChooser: () -> Unit = {},
    val onPlan: (routineId: Long) -> Unit = {},
    val onUnplan: (routineId: Long) -> Unit = {},
    val onMovePlanned: (routineId: Long, up: Boolean) -> Unit = { _, _ -> },
    /** Unused: the global schedule mode no longer changes behaviour. */
    val onScheduleModeChange: (ScheduleMode) -> Unit = {},
    val onTrainingDaysChange: (Set<DayOfWeek>) -> Unit = {},
)

@Composable
internal fun CalendarScreen(
    onOpenSession: (sessionId: Long) -> Unit,
    onNewSession: (date: LocalDate) -> Unit,
    onOpenMachine: (machineId: Long) -> Unit = {},
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val deletedText = stringResource(R.string.calendar_deleted)
    val undoLabel = stringResource(CoreUiR.string.undo)
    val failedText = stringResource(CoreUiR.string.error_generic)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                // Only sent once the repository write has finished.
                is CalendarEvent.OpenSession -> onOpenSession(event.sessionId)
                is CalendarEvent.NewSession -> onNewSession(event.date)
                is CalendarEvent.Deleted -> launch {
                    if (snackbar.showUndo(deletedText, undoLabel)) viewModel.restore(event.detail)
                }
                CalendarEvent.Failed -> launch { snackbar.showSnackbar(failedText) }
            }
        }
    }

    CalendarContent(
        state = state,
        actions = CalendarActions(
            onOpenGoal = viewModel::openGoal,
            onStepGoal = viewModel::stepGoal,
            onSaveGoal = viewModel::saveGoal,
            onDismissGoal = viewModel::dismissGoal,
            onPreviousMonth = viewModel::previousMonth,
            onNextMonth = viewModel::nextMonth,
            onSelectDay = viewModel::selectDay,
            onEditSession = onOpenSession,
            onOpenMachine = onOpenMachine,
            onDeleteSession = viewModel::askDelete,
            onConfirmDelete = viewModel::confirmDelete,
            onDismissDelete = viewModel::dismissDelete,
            onAddTraining = viewModel::addTraining,
            onOpenPlanChooser = viewModel::openPlanChooser,
            onDismissPlanChooser = viewModel::dismissPlanChooser,
            onPlan = viewModel::plan,
            onUnplan = viewModel::unplan,
            onMovePlanned = viewModel::reorderPlanned,
            onTrainingDaysChange = viewModel::setTrainingDays,
        ),
        snackbarHostState = snackbar,
    )
}

/** Drawn from its state alone, so screenshot tests can render it. */
@Composable
internal fun CalendarContent(
    state: CalendarUiState,
    actions: CalendarActions,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            WeekStrip(state, actions)
            MonthCard(state, actions)
            DayDetail(state, actions)
            ScheduleCard(state, actions)
        }
    }

    if (state.goalEditor != null) {
        GoalDialog(state.goalEditor, actions)
    }
    if (state.confirmDelete != null) {
        DeleteDialog(actions)
    }
    if (state.planChooser) {
        val open = state.routines.filter { r -> state.planned[state.selected].orEmpty().none { it.routineId == r.id } }
        PlanChooserDialog(open, actions)
    }
}
