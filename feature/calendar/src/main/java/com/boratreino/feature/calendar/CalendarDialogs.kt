package com.boratreino.feature.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.RoutineBadge
import com.boratreino.core.ui.Stepper
import com.boratreino.core.ui.R as CoreUiR

/** The routines to plan from: one tap on a routine plans it and closes. */
@Composable
internal fun PlanChooserDialog(routines: List<RoutineChoiceUi>, actions: CalendarActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissPlanChooser,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(stringResource(R.string.calendar_plan_title)) },
        text = {
            LazyColumn {
                items(routines, key = { it.id }) { routine ->
                    // The letter first: with a rotation the owner thinks "A, B, C", not the names.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { actions.onPlan(routine.id) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (routine.shortName.isNotBlank()) {
                            RoutineBadge(routine.shortName, selected = false)
                        }
                        Text(routine.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            BoraButton(
                text = stringResource(CoreUiR.string.cancel),
                onClick = actions.onDismissPlanChooser,
                modifier = Modifier.width(DIALOG_BUTTON_WIDTH),
                style = BoraButtonStyle.Text,
            )
        },
    )
}


internal val DIALOG_BUTTON_WIDTH = 120.dp

/** The weekly goal: a stepper (1 to 7) and Save. */
@Composable
internal fun GoalDialog(goal: Int, actions: CalendarActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissGoal,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(stringResource(R.string.calendar_goal_title)) },
        text = {
            Stepper(
                label = stringResource(R.string.calendar_goal_label),
                value = goal.toString(),
                onMinus = { actions.onStepGoal(false) },
                onPlus = { actions.onStepGoal(true) },
                onValueClick = {},
            )
        },
        confirmButton = {
            BoraButton(
                text = stringResource(CoreUiR.string.save),
                onClick = actions.onSaveGoal,
                modifier = Modifier.width(DIALOG_BUTTON_WIDTH),
            )
        },
        dismissButton = {
            BoraButton(
                text = stringResource(CoreUiR.string.cancel),
                onClick = actions.onDismissGoal,
                modifier = Modifier.width(DIALOG_BUTTON_WIDTH),
                style = BoraButtonStyle.Text,
            )
        },
    )
}

@Composable
internal fun DeleteDialog(actions: CalendarActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissDelete,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(stringResource(R.string.calendar_delete_title)) },
        text = { Text(stringResource(R.string.calendar_delete_message)) },
        confirmButton = {
            DangerTextButton(
                text = stringResource(CoreUiR.string.delete),
                onClick = actions.onConfirmDelete,
                modifier = Modifier.width(DIALOG_BUTTON_WIDTH),
            )
        },
        dismissButton = {
            BoraButton(
                text = stringResource(CoreUiR.string.cancel),
                onClick = actions.onDismissDelete,
                modifier = Modifier.width(DIALOG_BUTTON_WIDTH),
                style = BoraButtonStyle.Text,
            )
        },
    )
}
