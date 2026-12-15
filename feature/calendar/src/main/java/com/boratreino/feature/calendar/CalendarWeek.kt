package com.boratreino.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.boratreino.core.model.WeekGoalRules
import com.boratreino.core.ui.theme.Numbers
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The routine letter of a day label, or null when the day had no routine (the label is then a dot). */
internal fun letterOf(label: String?): String? = label?.takeIf { it.isNotBlank() && it != NO_ROUTINE_LABEL }

private const val NO_ROUTINE_LABEL = "•"

/**
 * This week at a glance: the goal ("2 of 4" big, streak; tapping opens the goal dialog) and the seven days as
 * round cells (trained = yellow, planned = dashed, today = accent ring); tapping a day selects it.
 */
@Composable
internal fun WeekStrip(state: CalendarUiState, actions: CalendarActions) {
    val start = WeekGoalRules.weekStart(state.today, state.firstDayOfWeek)
    val days = (0L until DAYS_IN_WEEK).map { start.plusDays(it) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = actions.onOpenGoal),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.calendar_week_title).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 13.sp,
                    letterSpacing = 0.08.em,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.calendar_week_goal, state.daysTrained, state.weeklyGoal),
                    style = MaterialTheme.typography.headlineLarge,
                    fontFamily = Numbers,
                    fontSize = 48.sp,
                    lineHeight = 48.sp,
                    letterSpacing = (-0.03).em,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = if (state.streak > 0) {
                    pluralStringResource(R.plurals.calendar_streak, state.streak, state.streak)
                } else {
                    pluralStringResource(R.plurals.calendar_streak_start, state.weeklyGoal, state.weeklyGoal)
                },
                modifier = Modifier.weight(1f).padding(start = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEach { date ->
                WeekCell(date, state, onClick = { actions.onSelectDay(date) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** One day of the strip: weekday initial, the mark, the day number. */
@Composable
private fun WeekCell(date: LocalDate, state: CalendarUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = state.dayLabels[date]
    val planned = state.planned[date].orEmpty()
    val trained = date in state.trainedDates || label != null
    val projected = state.projected[date]
    val kind = when {
        trained -> DayMarkKind.Trained
        planned.isNotEmpty() -> DayMarkKind.Planned
        projected != null -> DayMarkKind.Projected
        else -> DayMarkKind.Rest
    }
    val letter = when {
        trained -> letterOf(label)
        planned.isNotEmpty() -> planned.first().shortName.takeIf { it.isNotBlank() }
        else -> projected?.shortName?.takeIf { it.isNotBlank() }
    }
    val selected = date == state.selected
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        DayMark(
            kind = kind,
            size = 36.dp,
            isToday = date == state.today,
            restFill = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            when {
                letter != null -> Text(
                    letter,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = markContentColor(kind),
                    maxLines = 1,
                )
                kind == DayMarkKind.Trained -> CheckMark()
                else -> Unit
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = Numbers,
            fontWeight = if (date == state.today) FontWeight.ExtraBold else FontWeight.Normal,
        )
    }
}

private const val DAYS_IN_WEEK = 7L
