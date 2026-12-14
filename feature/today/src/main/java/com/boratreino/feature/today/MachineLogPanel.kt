package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.boratreino.core.ui.formatKg
import com.boratreino.core.ui.weightLabel
import com.boratreino.core.ui.draftText
import com.boratreino.core.ui.amountLabel
import com.boratreino.core.model.SetDraft
import com.boratreino.core.model.SetMeasure
import com.boratreino.core.model.LoggingRules
import com.boratreino.core.model.hasLoad
import com.boratreino.core.model.measure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import com.boratreino.core.model.RestTimerRules
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.SetType
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraButtonStyle
import com.boratreino.core.ui.SetTypeChips
import com.boratreino.core.ui.setTypeLabel
import com.boratreino.core.ui.MachineThumb
import androidx.compose.runtime.mutableStateOf
import com.boratreino.core.ui.targetText
import com.boratreino.core.ui.R as CoreUiR

/**
 * The rest timer while a rest runs: a Card block with the ring and "Rest 1:12" big on the first row, +30 s and Skip
 * on a second row at the right (so the text never fights the buttons for width, even in Portuguese or at font scale 2).
 */
@Composable
private fun RestBar(remainingSeconds: Int, totalSeconds: Int, onExtend: () -> Unit, onSkip: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Monolito.Card)
            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RestRing(RestTimerRules.progress(remainingSeconds, totalSeconds))
            Text(
                stringResource(R.string.today_rest, RestTimerRules.format(remainingSeconds)),
                modifier = Modifier.weight(1f).padding(end = 10.dp),
                fontFamily = Numbers,
                fontWeight = FontWeight.Medium,
                fontSize = 26.sp,
                color = Monolito.Ink,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = onExtend,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Monolito.Outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Monolito.Ink),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(stringResource(R.string.today_rest_extend, RestTimerRules.EXTEND_SECONDS))
            }
            TextButton(
                onClick = onSkip,
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Monolito.Muted),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text(stringResource(R.string.today_rest_skip))
            }
        }
    }
}

/** The rest's 44 dp ring: an accent arc (the part of the rest still to go) on a dark track. */
@Composable
private fun RestRing(fraction: Float) {
    val accent = Monolito.Brand
    val track = Monolito.Tile
    Canvas(Modifier.size(44.dp)) {
        val stroke = 4.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
        val sweep = 360f * fraction.coerceIn(0f, 1f)
        if (sweep > 0f) drawArc(accent, -90f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** The one filled button of the exercise screen: 68 dp, label in the numbers font. One tap logs. */
@Composable
internal fun LogButton(text: String, onClick: () -> Unit, enabled: Boolean) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Monolito.Brand,
            contentColor = Monolito.OnBrand,
            disabledContainerColor = Monolito.Brand.copy(alpha = 0.38f),
            disabledContentColor = Monolito.OnBrand.copy(alpha = 0.38f),
        ),
    ) {
        Text(
            text,
            fontFamily = Numbers,
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The fixed bottom panel: rest block (while resting), weight and reps, ONE Log button, then the quiet set-type / warm-up row. */
@Composable
internal fun LogPanel(machine: Machine, state: MachineUiState, actions: MachineActions) {
    var typeSheet by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.restSeconds?.let { RestBar(it, state.restTotalSeconds, actions.onExtendRest, actions.onSkipRest) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (machine.kind.hasLoad) {
                    BigStepper(
                        label = weightLabel(machine),
                        value = formatKg(state.weightKg),
                        onMinus = { actions.onStepWeight(false) },
                        onPlus = { actions.onStepWeight(true) },
                        onValueClick = { actions.onOpenPad(PadTarget.WEIGHT) },
                        modifier = Modifier.weight(1f),
                    )
                }
                when (machine.kind.measure) {
                    SetMeasure.SECONDS -> BigStepper(
                        label = amountLabel(machine),
                        value = state.seconds.toString(),
                        onMinus = { actions.onStepSeconds(false) },
                        onPlus = { actions.onStepSeconds(true) },
                        onValueClick = { actions.onOpenPad(PadTarget.SECONDS) },
                        modifier = Modifier.weight(1f),
                    )
                    SetMeasure.METRES -> BigStepper(
                        label = amountLabel(machine),
                        value = state.distanceM.toString(),
                        onMinus = { actions.onStepMetres(false) },
                        onPlus = { actions.onStepMetres(true) },
                        onValueClick = { actions.onOpenPad(PadTarget.DISTANCE) },
                        modifier = Modifier.weight(1f),
                    )
                    else -> BigStepper(
                        label = stringResource(R.string.today_reps),
                        value = state.reps.toString(),
                        onMinus = { actions.onStepReps(false) },
                        onPlus = { actions.onStepReps(true) },
                        onValueClick = { actions.onOpenPad(PadTarget.REPS) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            val logText = if (machine.kind.measure != SetMeasure.REPS) {
                stringResource(R.string.machine_log_measured, draftText(machine, currentDraft(state)))
            } else if (machine.kind == MachineKind.BODYWEIGHT_REPS && state.weightKg <= 0.0) {
                LocalContext.current.resources.getQuantityString(R.plurals.machine_log_reps, state.reps, state.reps)
            } else {
                stringResource(
                    R.string.machine_log_value,
                    stringResource(CoreUiR.string.weight_kg, formatKg(state.weightKg)),
                    state.reps,
                )
            }
            // The one filled button on the screen, and the biggest target: one tap logs the set.
            LogButton(
                text = logText,
                onClick = actions.onLogSet,
                enabled = LoggingRules.canLog(currentDraft(state), machine.kind),
            )
            val activeType = if (state.logType != SetType.NORMAL) state.logType else if (state.warmupOn) SetType.WARMUP else SetType.NORMAL
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { typeSheet = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Monolito.Muted),
                ) {
                    Text(stringResource(R.string.machine_set_type, setTypeLabel(activeType)))
                    Icon(
                        painterResource(CoreUiR.drawable.ic_expand_more),
                        contentDescription = null,
                        modifier = Modifier.padding(start = 4.dp).size(18.dp),
                    )
                }
                if (state.warmupPlan.isNotEmpty()) {
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = actions.onOpenWarmups,
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = Monolito.Muted),
                    ) {
                        Text(stringResource(R.string.today_warmup_sets))
                    }
                }
            }
        }
    }
    if (typeSheet) {
        val activeType = if (state.logType != SetType.NORMAL) state.logType else if (state.warmupOn) SetType.WARMUP else SetType.NORMAL
        SetTypeSheet(
            selected = activeType,
            onSelect = {
                actions.onSetType(it)
                typeSheet = false
            },
            onDismiss = { typeSheet = false },
        )
    }
}

/** The set-type chips (Normal / Warm-up / Drop / Failure) in a small sheet; picking one closes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetTypeSheet(selected: SetType, onSelect: (SetType) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(CoreUiR.string.set_type_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SetTypeChips(selected = selected, onSelect = onSelect)
        }
    }
}

/** Replaces the Log panel when the exercise has all its programmed sets: what is next, one tap each. */
@Composable
internal fun CompletePanel(state: MachineUiState, actions: MachineActions) {
    val programmed = state.programmedSets ?: return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().heightIn(max = 380.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    painterResource(CoreUiR.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Column {
                    Text(
                        stringResource(R.string.machine_complete_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.machine_complete_sets, minOf(state.doneSets, programmed), programmed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.nextExercises.isNotEmpty()) {
                Text(
                    stringResource(R.string.machine_next_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.nextExercises.forEach { next ->
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { actions.onOpenNext(next.machine.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MachineThumb(next.machine, size = 40.dp)
                        Text(
                            next.machine.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (next.machine.kind != MachineKind.CARDIO) {
                            Text(
                                targetText(next.target, next.machine.kind),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            BoraButton(
                text = stringResource(R.string.machine_complete_back),
                onClick = actions.onBack,
                modifier = Modifier.fillMaxWidth(),
                style = BoraButtonStyle.Tonal,
            )
            BoraButton(
                text = stringResource(R.string.machine_complete_extra),
                onClick = actions.onExtraSet,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = BoraButtonStyle.Text,
            )
        }
    }
}

/** The optional warm-up suggestion: one line per set, one tap to log them all. */
@Composable
internal fun WarmupDialog(machine: Machine, plan: List<SetDraft>, actions: MachineActions) {
    AlertDialog(
        onDismissRequest = actions.onCloseWarmups,
        title = { Text(stringResource(R.string.today_warmup_sets)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.forEach { Text(draftText(machine, it), style = MaterialTheme.typography.titleMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onLogWarmups) { Text(stringResource(R.string.today_log_warmups)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onCloseWarmups) { Text(stringResource(R.string.today_close)) }
        },
    )
}

/** "New record: 125 kg" as a one-line chip, shown for a few seconds after the set is logged. */
@Composable
internal fun RecordCard(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().recordScaleIn(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(CoreUiR.drawable.ic_emoji_events), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** A one-shot spring scale-in from 60 % when the badge first enters composition; no infinite animation. */
@Composable
internal fun Modifier.recordScaleIn(): Modifier {
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** The steppers' current values as a draft, for the Log button text and the "next" row. */
internal fun currentDraft(state: MachineUiState): SetDraft =
    SetDraft(state.weightKg, state.reps, SetType.NORMAL, state.seconds, state.distanceM)
