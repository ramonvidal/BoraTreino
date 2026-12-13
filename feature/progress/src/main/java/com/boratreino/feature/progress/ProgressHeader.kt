package com.boratreino.feature.progress

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boratreino.core.model.StatsPeriod
import com.boratreino.core.ui.R as CoreUiR

/**
 * The one header of the Progress tab: the title with the period pill at its right (hidden when
 * [showPeriod] is false), and one row of page chips. The pill opens the period sheet.
 */
/** Added to a label's length to get its tab weight in the page row. */
private const val TAB_WEIGHT_PADDING = 2

/** Screen title size in sp (44 to 64 in the Monolito look). */
private const val TITLE_SIZE = 44

/**
 * One tab of the page row: the BoraChip look (Ink fill when selected, outlined otherwise, pill) with a small side padding
 * and a single line, so the labels fit at 360 dp in English and Portuguese ("Exercícios", "Hábito").
 */
@Composable
private fun PageTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.inverseSurface else Color.Transparent)
            .border(1.dp, if (selected) scheme.inverseSurface else scheme.outline, CircleShape)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .semantics { contentDescription = label }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.inverseOnSurface else scheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ProgressHeader(
    page: ProgressPage,
    onPage: (ProgressPage) -> Unit,
    period: StatsPeriod,
    onPeriod: (StatsPeriod) -> Unit,
    showPeriod: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(start = PageSidePadding, top = 16.dp, end = PageSidePadding, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.progress_title),
                style = numberStyle(TITLE_SIZE),
                modifier = Modifier.weight(1f),
            )
            if (showPeriod) PeriodSelector(period, onPeriod)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProgressPage.entries.forEach { option ->
                val label = stringResource(pageLabel(option))
                // The chips share the row by label length, so "Exercises" does not take more than it needs.
                PageTab(
                    label = label,
                    selected = option == page,
                    onClick = { onPage(option) },
                    modifier = Modifier.weight((label.length + TAB_WEIGHT_PADDING).toFloat()),
                )
            }
        }
    }
}

/** The header of the Analysis level: back arrow, "Detailed analysis" and the period pill. */
@Composable
internal fun AnalysisHeader(
    period: StatsPeriod,
    onPeriod: (StatsPeriod) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = PageSidePadding, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(CoreUiR.drawable.ic_back), contentDescription = stringResource(CoreUiR.string.back))
        }
        Text(
            stringResource(R.string.analysis_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        PeriodSelector(period, onPeriod)
    }
}

/** The period pill and the sheet it opens, shared by both headers. */
@Composable
private fun PeriodSelector(period: StatsPeriod, onPeriod: (StatsPeriod) -> Unit, modifier: Modifier = Modifier) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    PeriodPill(period, onClick = { sheetOpen = true }, modifier = modifier)
    if (sheetOpen) {
        PeriodSheet(
            selected = period,
            onSelect = {
                onPeriod(it)
                sheetOpen = false
            },
            onDismiss = { sheetOpen = false },
        )
    }
}

private fun pageLabel(page: ProgressPage): Int = when (page) {
    ProgressPage.OVERVIEW -> R.string.progress_page_overview
    ProgressPage.EXERCISES -> R.string.progress_page_machines
}

@Composable
private fun PeriodPill(period: StatsPeriod, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = periodLabel(period)
    val description = stringResource(R.string.stats_period_pill_description, label)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.heightIn(min = 40.dp).semantics {
            contentDescription = description
            role = Role.Button
        },
    ) {
        Row(
            Modifier.heightIn(min = 40.dp).padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Icon(painterResource(CoreUiR.drawable.ic_expand_more), contentDescription = null, modifier = Modifier.size(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSheet(selected: StatsPeriod, onSelect: (StatsPeriod) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        PeriodSheetContent(selected, onSelect)
    }
}

/** The title and the five periods as large radio rows; the chosen one has a check and bold text. */
@Composable
internal fun PeriodSheetContent(
    selected: StatsPeriod,
    onSelect: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Text(
            stringResource(R.string.stats_period_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        StatsPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .selectable(selected = isSelected, onClick = { onSelect(period) }, role = Role.RadioButton)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    periodLabel(period),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                    Icon(
                        painterResource(CoreUiR.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                } else {
                    Spacer(Modifier.width(24.dp))
                }
            }
        }
    }
}
