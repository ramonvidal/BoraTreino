package com.boratreino.core.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The ONE selectable chip of the app: selected = Ink fill (inverseSurface) with Page text (inverseOnSurface) and no
 * check (the fill already says "selected"), unselected = transparent with an Outline border and onSurface text.
 * Pill-shaped, at least 48 dp tall (the minimum touch target; [large] only changes the label), labelLarge, content description taken from the label.
 */
@Composable
fun BoraChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    large: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val disabledContent = scheme.onSurface.copy(alpha = 0.38f)
    val disabledSelected = scheme.onSurface.copy(alpha = 0.12f)
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = scheme.onSurface,
            iconColor = scheme.onSurface,
            disabledContainerColor = Color.Transparent,
            disabledLabelColor = disabledContent,
            disabledLeadingIconColor = disabledContent,
            selectedContainerColor = scheme.inverseSurface,
            selectedLabelColor = scheme.inverseOnSurface,
            selectedLeadingIconColor = scheme.inverseOnSurface,
            disabledSelectedContainerColor = disabledSelected,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = scheme.outline,
            selectedBorderColor = Color.Transparent,
            disabledBorderColor = scheme.outline.copy(alpha = 0.38f),
            disabledSelectedBorderColor = Color.Transparent,
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = label },
    )
}
