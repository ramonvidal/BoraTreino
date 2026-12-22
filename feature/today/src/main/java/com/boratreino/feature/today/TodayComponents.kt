package com.boratreino.feature.today

import android.content.res.Resources
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.boratreino.core.model.Machine
import com.boratreino.core.ui.BoraButton
import com.boratreino.core.ui.BoraCard
import com.boratreino.core.ui.MachineThumb
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import com.boratreino.core.ui.R as CoreUiR

/** "3 exercises · 9 sets", with the right singular forms. */
internal fun Resources.machinesAndSets(machines: Int, sets: Int, records: Int = 0): String {
    val base = getString(
        R.string.today_machines_and_sets,
        getQuantityString(R.plurals.today_machines, machines, machines),
        getQuantityString(R.plurals.today_sets, sets, sets),
    )
    return if (records > 0) {
        getString(R.string.today_summary_with_records, base, getQuantityString(R.plurals.today_records, records, records))
    } else {
        base
    }
}

/** A tappable white card with a title and an optional grey line, at least 64 dp tall (the picker's rows). */
@Composable
internal fun MachineRow(
    title: String,
    supporting: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    BoraCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (supporting != null) {
                    Text(
                        supporting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

/** A small muted label above a group of rows (12 sp, letter-spaced). */
@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    SmallLabel(text, modifier.padding(top = 12.dp))
}

/** The small label of the Monolito look: 12 sp, 0.08 em letter spacing, Muted. */
@Composable
internal fun SmallLabel(text: String, modifier: Modifier = Modifier, color: Color = Monolito.Muted) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        fontSize = 12.sp,
        letterSpacing = 0.08.em,
        color = color,
    )
}

/** The row picture for a stored machine (the shared 48 dp tile). */
@Composable
internal fun RowThumb(machine: Machine) {
    MachineThumb(machine, size = 48.dp)
}

/** The screen's main action when there is no routine: a filled button with a plus. */
@Composable
internal fun AddButton(text: String, onClick: () -> Unit) {
    BoraButton(
        text = text,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = CoreUiR.drawable.ic_add,
    )
}

/** A quiet text button (labelLarge, ink, at least 40 dp tall) with an optional icon before or after the label. */
@Composable
internal fun QuietTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: Int? = null,
    trailingIcon: Int? = null,
) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 40.dp)) {
        if (leadingIcon != null) {
            Icon(painterResource(leadingIcon), contentDescription = null, Modifier.size(18.dp), tint = Monolito.Ink)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Monolito.Ink,
            maxLines = 1,
            softWrap = false,
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(4.dp))
            Icon(painterResource(trailingIcon), contentDescription = null, Modifier.size(18.dp), tint = Monolito.Ink)
        }
    }
}

/** "2/3": the sets logged of the target, in the numbers font; the accent while it is the current exercise. */
@Composable
internal fun SetCount(done: Int, target: Int, modifier: Modifier = Modifier, color: Color = Monolito.Muted) {
    Text(
        "$done/$target",
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        fontFamily = Numbers,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        color = color,
    )
}

/** A thin line between two rows of the same card. */
@Composable
internal fun RowDivider() {
    HorizontalDivider(color = Monolito.Line, thickness = 1.dp)
}

/** The hero's 4 dp progress bar: an accent bar on a dark track. */
@Composable
internal fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    val target = fraction.coerceIn(0f, 1f)
    val shown by animateFloatAsState(target, tween(400), label = "progress")
    Box(modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Monolito.Tile)) {
        if (shown > 0f) Box(Modifier.fillMaxWidth(shown).height(4.dp).clip(CircleShape).background(Monolito.Brand))
    }
}
