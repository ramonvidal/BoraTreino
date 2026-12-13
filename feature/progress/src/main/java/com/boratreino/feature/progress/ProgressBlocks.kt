package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.boratreino.core.ui.theme.Numbers

/** Side padding of every Progress page (the Monolito look uses 24 dp). */
internal val PageSidePadding = 24.dp

/**
 * A section of a Progress page on the Monolito look: no card, just a hairline above it (1 dp Line) and
 * vertical room, so lists read as dividers instead of white boxes.
 */
@Composable
internal fun SectionBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), content = content)
    }
}

/** A big number in Space Grotesk Bold (hero values, records, percentages). */
@Composable
internal fun numberStyle(size: Int): TextStyle = MaterialTheme.typography.displaySmall.copy(
    fontFamily = Numbers,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = (size * 1.05f).sp,
    letterSpacing = (-0.02f).em,
)

/** The small muted caption above a number or a group (12 sp, wide tracking). */
@Composable
internal fun captionStyle(): TextStyle = MaterialTheme.typography.labelMedium.copy(
    fontSize = 12.sp,
    letterSpacing = 0.08.em,
)
