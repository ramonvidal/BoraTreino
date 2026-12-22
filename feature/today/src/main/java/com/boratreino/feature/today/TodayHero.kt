package com.boratreino.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.RoutineChoice
import com.boratreino.core.ui.BoraSwitchColors
import com.boratreino.core.ui.BoraChip
import com.boratreino.core.ui.label
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import com.boratreino.core.ui.R as CoreUiR

/**
 * The top of Today in the Monolito look (no card): the date line, the routine name huge, optional progress
 * (the percentage in the accent, [subtitle] beside it, a 4 dp bar), then [content] (the main button and the quiet actions).
 */
@Composable
internal fun HeroCard(
    date: String?,
    title: String,
    subtitle: String?,
    ringFraction: Float?,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (date != null) SmallLabel(date)
            Text(
                title,
                style = MaterialTheme.typography.displayLarge,
                fontSize = 56.sp,
                lineHeight = 56.sp,
                letterSpacing = (-0.03).em,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = Monolito.Ink,
            )
            if (ringFraction != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${(ringFraction.coerceIn(0f, 1f) * 100).toInt()}%",
                        fontFamily = Numbers,
                        fontWeight = FontWeight.Medium,
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        color = Monolito.Brand,
                    )
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            modifier = Modifier.padding(bottom = 6.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Monolito.Muted,
                        )
                    }
                }
                ProgressBar(ringFraction)
            } else if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Monolito.Muted)
            }
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}

/** The hero's one filled button, 64 dp tall: the label in the numbers font, an optional icon at the right. */
@Composable
internal fun HeroButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, trailingIcon: Int? = null) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 64.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Monolito.Brand, contentColor = Monolito.OnBrand),
        contentPadding = PaddingValues(horizontal = 22.dp),
    ) {
        Text(
            text,
            modifier = Modifier.weight(1f),
            fontFamily = Numbers,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(12.dp))
            Icon(painterResource(trailingIcon), contentDescription = null, Modifier.size(24.dp))
        }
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
        Modifier.heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) { open = true }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // fill = false: a long name wraps and still leaves room for the arrow.
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Monolito.Muted,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(4.dp))
        Icon(painterResource(CoreUiR.drawable.ic_expand_more), contentDescription = null, Modifier.size(18.dp), tint = Monolito.Muted)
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
