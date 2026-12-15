package com.boratreino.feature.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boratreino.core.model.CalendarRules
import com.boratreino.core.ui.theme.Numbers
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import com.boratreino.core.ui.R as CoreUiR

/** The month header with its arrows, the weekday initials, the grid of days and the legend. */
@Composable
internal fun MonthCard(state: CalendarUiState, actions: CalendarActions) {
    val monthFormat = remember { DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault()) }
    val grid = remember(state.month, state.firstDayOfWeek) { CalendarRules.monthGrid(state.month, state.firstDayOfWeek) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = actions.onPreviousMonth, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(CoreUiR.drawable.ic_back), stringResource(R.string.calendar_previous_month))
            }
            Text(
                state.month.format(monthFormat),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontFamily = Numbers,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
            IconButton(onClick = actions.onNextMonth, modifier = Modifier.size(48.dp)) {
                // No forward chevron in :core:ui: the back arrow, turned around.
                Icon(
                    painterResource(CoreUiR.drawable.ic_back),
                    stringResource(R.string.calendar_next_month),
                    modifier = Modifier.rotate(180f),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            for (offset in 0L until 7L) {
                val day = state.firstDayOfWeek.plus(offset)
                Text(
                    day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    modifier = Modifier.weight(1f).heightIn(min = 28.dp).wrapContentHeight(Alignment.CenterVertically),
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        grid.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f)) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                label = state.dayLabels[date],
                                planned = state.planned[date].orEmpty(),
                                projected = state.projected[date],
                                isToday = date == state.today,
                                isSelected = date == state.selected,
                                isFuture = date.isAfter(state.today),
                                onClick = { actions.onSelectDay(date) },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Legend()
    }
}

/** One line under the grid: what the filled dot and the two dashed rings mean. */
@Composable
private fun Legend() {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DayMark(DayMarkKind.Trained, 12.dp) {}
        Text(
            stringResource(R.string.calendar_legend_trained),
            modifier = Modifier.padding(start = 6.dp, end = 16.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DayMark(DayMarkKind.Planned, 12.dp) {}
        Text(
            stringResource(R.string.calendar_legend_planned),
            modifier = Modifier.padding(start = 6.dp, end = 16.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DayMark(DayMarkKind.Projected, 12.dp) {}
        Text(
            stringResource(R.string.calendar_legend_rotation),
            modifier = Modifier.padding(start = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * One day of the grid, 48 dp tall (the minimum touch target): a round mark with the day number (and the routine letter under it when the day
 * is trained or planned). Trained = filled yellow, planned = dashed outline, rotation = lighter dashed outline, today = accent ring, selected = tile.
 */
@Composable
private fun DayCell(
    date: LocalDate,
    label: String?,
    planned: List<PlannedUi>,
    projected: ProjectedUi?,
    isToday: Boolean,
    isSelected: Boolean,
    isFuture: Boolean,
    onClick: () -> Unit,
) {
    val kind = when {
        label != null -> DayMarkKind.Trained
        planned.isNotEmpty() -> DayMarkKind.Planned
        projected != null -> DayMarkKind.Projected
        else -> DayMarkKind.Rest
    }
    val letter = when {
        label != null -> letterOf(label)
        planned.isNotEmpty() -> planned.first().shortName.takeIf { it.isNotBlank() }
        else -> projected?.shortName?.takeIf { it.isNotBlank() }
    }
    Box(
        Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        DayMark(kind = kind, size = 40.dp, isToday = isToday, selected = isSelected) {
            CellText(
                number = date.dayOfMonth.toString(),
                letter = letter,
                color = if (kind == DayMarkKind.Rest && isFuture) MaterialTheme.colorScheme.onSurfaceVariant else markContentColor(kind),
                bold = isToday,
            )
        }
    }
}
