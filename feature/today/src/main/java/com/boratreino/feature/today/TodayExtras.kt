package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boratreino.core.model.DayKind
import java.text.NumberFormat
import com.boratreino.core.ui.R as CoreUiR

/** Under the list: "Repeat last time" (opens the two repeat options) and "Add exercise", both quiet text buttons. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuietActions(offer: RepeatOfferUi?, actions: TodayActions) {
    val resources = LocalContext.current.resources
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
    ) {
        if (offer != null) {
            var open by rememberSaveable { mutableStateOf(false) }
            Box {
                QuietTextButton(
                    text = stringResource(R.string.today_repeat_menu),
                    onClick = { open = true },
                    trailingIcon = CoreUiR.drawable.ic_expand_more,
                )
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(stringResource(R.string.today_repeat_same), fontWeight = FontWeight.Bold)
                                Text(
                                    resources.machinesAndSets(offer.machineCount, offer.setCount),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = { open = false; actions.onRepeatSame() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.today_repeat_suggested), fontWeight = FontWeight.Bold) },
                        onClick = { open = false; actions.onRepeatSuggested() },
                    )
                }
            }
        }
        QuietTextButton(
            text = stringResource(R.string.today_add_machine),
            onClick = actions.onAddMachine,
            leadingIcon = CoreUiR.drawable.ic_add,
        )
    }
}

/** One quiet grey line with the day's estimated energy need; nothing without an estimate. Never part of the logging path. */
internal fun LazyListScope.energyLine(energy: DayEnergyUi?) {
    if (energy == null) return
    item(key = "energy") {
        val amount = NumberFormat.getIntegerInstance().format(energy.kcal)
        val kcalText = if (energy.kind == DayKind.REST) stringResource(R.string.today_energy_rest, amount)
        else stringResource(R.string.today_energy_day, amount)
        val proteinText = energy.proteinGrams?.let { stringResource(R.string.today_protein, it) }
        Text(
            if (proteinText == null) kcalText else stringResource(R.string.today_energy_with_protein, kcalText, proteinText),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "Skip Pull-ups today?": skip for this training, take it out of the ficha, or cancel. */
@Composable
internal fun SkipMachineDialog(dialog: SkipDialog, actions: TodayActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissSkip,
        title = { Text(stringResource(R.string.today_skip_title, dialog.machine.name)) },
        text = {
            OutlinedButton(
                onClick = actions.onRemoveFromRoutine,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.today_remove_from, dialog.routineName)) }
        },
        confirmButton = {
            TextButton(onClick = actions.onSkipToday) { Text(stringResource(R.string.today_skip_today)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissSkip) { Text(stringResource(CoreUiR.string.cancel)) }
        },
    )
}

/** Draws the picture and returns the chooser that shares it. Throws when anything fails; the caller shows the failure. */
internal fun shareChooser(context: android.content.Context, summary: SummaryUi): android.content.Intent {
    val texts = summaryTexts(context.resources, summary.summary)
    val file = renderSummaryPng(context, summary, texts)
    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(android.content.Intent.EXTRA_STREAM, uri)
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return android.content.Intent.createChooser(send, null)
}
