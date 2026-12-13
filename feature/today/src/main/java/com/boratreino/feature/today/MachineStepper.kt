package com.boratreino.feature.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boratreino.core.ui.holdRepeat
import com.boratreino.core.ui.theme.Monolito
import com.boratreino.core.ui.theme.Numbers
import com.boratreino.core.ui.R as CoreUiR

/**
 * Label (small, letter-spaced), a 72 sp tappable number in the numbers font (tap = type it), and two outlined
 * - and + buttons under it (hold = repeat).
 */
@Composable
internal fun BigStepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onValueClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SmallLabel(label)
        // A big number stays 72 sp whatever the phone's font size: it is already large and has no room to grow.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, 1f))) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 76.dp)
                    .clickable(onClickLabel = stringResource(R.string.machine_type_value), onClick = onValueClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    value,
                    fontFamily = Numbers,
                    fontWeight = FontWeight.Bold,
                    fontSize = 72.sp,
                    lineHeight = 72.sp,
                    letterSpacing = (-0.03).em,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    color = Monolito.Ink,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigStepButton(CoreUiR.drawable.ic_remove, stringResource(CoreUiR.string.stepper_minus, label), onMinus, Modifier.weight(1f))
            BigStepButton(CoreUiR.drawable.ic_add, stringResource(CoreUiR.string.stepper_plus, label), onPlus, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BigStepButton(icon: Int, description: String, onStep: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.heightIn(min = 52.dp).clip(shape).border(1.dp, Monolito.Outline, shape).holdRepeat(description, onStep),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp), tint = Monolito.Ink)
    }
}
