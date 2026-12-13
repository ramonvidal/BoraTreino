package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.ui.BoraSwitchColors
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.label
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.R as CoreUiR

/** The card at the top (Card colour, was yellow in the Sunny look; stage 2 reworks it): date, title, optional subtitle and progress ring, then [content] (switcher and the main button). */
@Composable
internal fun HeroCard(
    date: String?,
    title: String,
    subtitle: String?,
    ringFraction: Float?,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(end = if (ringFraction != null) 12.dp else 0.dp)) {
                if (date != null) {
                    Text(
                        date,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Monolito.Ink.copy(alpha = 0.75f),
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Monolito.Ink,
                )
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Monolito.Ink.copy(alpha = 0.85f))
                }
            }
            if (ringFraction != null) ProgressRing(ringFraction)
        }
        content()
    }
}

/** The small pill in the hero that names the routine and opens the routine sheet. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RoutineSwitcher(routines: RoutineUi, onChoose: (RoutineChoice) -> Unit, onExtra: (Boolean) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val name = routines.activeName
    val base = when {
        name == null -> stringResource(R.string.today_free)
        routines.chips.any { it.selected && it.suggested } && !routines.extra -> stringResource(R.string.today_switcher_next, name)
        else -> name
    }
    val label = if (name != null && routines.extra) stringResource(R.string.today_switcher_extra, base) else base
    Row(
        Modifier.heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(Monolito.Ink.copy(alpha = 0.1f))
            .clickable(role = Role.Button) { open = true }
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Monolito.Ink)
        Spacer(Modifier.width(4.dp))
        Icon(painterResource(CoreUiR.drawable.ic_expand_more), contentDescription = null, Modifier.size(18.dp), tint = Monolito.Ink)
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(R.string.today_switcher_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    routines.chips.forEach { chip ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BoraChip(
                                label = chip.shortName,
                                selected = chip.selected,
                                onClick = { open = false; onChoose(RoutineChoice.Chosen(chip.id)) },
                                large = true,
                            )
                            if (chip.suggested && !chip.selected) {
                                Text(
                                    stringResource(R.string.today_chip_next),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    BoraChip(
                        label = stringResource(R.string.today_free),
                        selected = routines.freeSelected,
                        onClick = { open = false; onChoose(RoutineChoice.Free) },
                        large = true,
                    )
                }
                if (routines.activeName != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .toggleable(value = routines.extra, role = Role.Switch, onValueChange = onExtra),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.today_extra), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(R.string.today_extra_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = routines.extra, onCheckedChange = null, colors = BoraSwitchColors())
                    }
                }
            }
        }
    }
}
