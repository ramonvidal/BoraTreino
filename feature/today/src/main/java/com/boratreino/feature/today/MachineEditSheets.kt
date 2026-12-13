package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.boratreino.core.ui.formatKg
import com.boratreino.core.ui.weightLabel
import com.boratreino.core.ui.amountLabel
import com.boratreino.core.model.SetDraft
import com.boratreino.core.model.SetMeasure
import com.boratreino.core.model.LoggingRules
import com.boratreino.core.model.hasLoad
import com.boratreino.core.model.measure
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.CardioRules
import com.boratreino.core.model.Machine
import com.boratreino.core.ui.SetTypeChips
import androidx.compose.runtime.mutableStateOf
import com.boratreino.core.ui.Stepper
import com.boratreino.core.ui.R as CoreUiR

/** Fix or delete a logged cardio set: the same steppers, Save and Delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditCardioSheet(editor: CardioEditor, actions: MachineActions) {
    ModalBottomSheet(
        onDismissRequest = actions.onDismissCardioEditor,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.today_set_number, editor.number), style = MaterialTheme.typography.titleLarge)
            var distanceShown by remember { mutableStateOf(editor.draft.distanceM > 0) }
            LaunchedEffect(editor.draft.distanceM > 0) { if (editor.draft.distanceM > 0) distanceShown = true }
            CardioSteppers(
                draft = editor.draft,
                showDistance = distanceShown,
                onShowDistance = { distanceShown = true },
                onMinutes = actions.onStepEditorMinutes,
                onCalories = actions.onStepEditorCalories,
                onDistance = actions.onStepEditorDistance,
                onIntensity = actions.onStepEditorIntensity,
                onOpenPad = actions.onOpenEditorCardioPad,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = actions.onDeleteCardioEditor,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(painterResource(CoreUiR.drawable.ic_delete), contentDescription = null)
                    Text(stringResource(R.string.today_delete), Modifier.padding(start = 8.dp))
                }
                Button(
                    onClick = actions.onSaveCardioEditor,
                    enabled = CardioRules.canLog(editor.draft),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    ),
                ) {
                    Text(stringResource(CoreUiR.string.save))
                }
            }
        }
    }
}

/** Fix or delete a logged set: the two steppers, Save and Delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditSetSheet(machine: Machine, editor: SetEditor, actions: MachineActions) {
    ModalBottomSheet(
        onDismissRequest = actions.onDismissEditor,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.today_set_number, editor.number), style = MaterialTheme.typography.titleLarge)
            if (machine.kind.hasLoad) {
                Stepper(
                    label = weightLabel(machine),
                    value = formatKg(editor.weightKg),
                    onMinus = { actions.onStepEditorWeight(false) },
                    onPlus = { actions.onStepEditorWeight(true) },
                    onValueClick = { actions.onOpenPad(PadTarget.EDIT_WEIGHT) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            when (machine.kind.measure) {
                SetMeasure.SECONDS -> Stepper(
                    label = amountLabel(machine),
                    value = editor.seconds.toString(),
                    onMinus = { actions.onStepEditorSeconds(false) },
                    onPlus = { actions.onStepEditorSeconds(true) },
                    onValueClick = { actions.onOpenPad(PadTarget.EDIT_SECONDS) },
                    modifier = Modifier.fillMaxWidth(),
                )
                SetMeasure.METRES -> Stepper(
                    label = amountLabel(machine),
                    value = editor.distanceM.toString(),
                    onMinus = { actions.onStepEditorMetres(false) },
                    onPlus = { actions.onStepEditorMetres(true) },
                    onValueClick = { actions.onOpenPad(PadTarget.EDIT_DISTANCE) },
                    modifier = Modifier.fillMaxWidth(),
                )
                else -> Stepper(
                    label = stringResource(R.string.today_reps),
                    value = editor.reps.toString(),
                    onMinus = { actions.onStepEditorReps(false) },
                    onPlus = { actions.onStepEditorReps(true) },
                    onValueClick = { actions.onOpenPad(PadTarget.EDIT_REPS) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(stringResource(CoreUiR.string.set_type_title), style = MaterialTheme.typography.labelLarge)
            SetTypeChips(selected = editor.type, onSelect = actions.onEditorType)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = actions.onDeleteEditor,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(painterResource(CoreUiR.drawable.ic_delete), contentDescription = null)
                    Text(stringResource(R.string.today_delete), Modifier.padding(start = 8.dp))
                }
                Button(
                    onClick = actions.onSaveEditor,
                    enabled = LoggingRules.canLog(SetDraft(editor.weightKg, editor.reps, editor.type, editor.seconds, editor.distanceM), machine.kind),
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    ),
                ) {
                    Text(stringResource(CoreUiR.string.save))
                }
            }
        }
    }
}
