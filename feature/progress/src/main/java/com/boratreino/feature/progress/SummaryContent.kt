package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * The Summary tab: the quick "Your body" card (log weight or a measurement in one tap), "What matters now",
 * Frequency, the Habit tiles and the Cardio, Patterns and Workload cards that have data. Drawn from its state alone;
 * it hosts the one log sheet (see [rememberMeasurementLogger]).
 */
@Composable
internal fun SummaryContent(
    state: StatsUiState,
    actions: StatsActions,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val report = state.report
    val scope = rememberCoroutineScope()
    val openLog = rememberMeasurementLogger(state, actions)
    val keys = pageItemKeys(ProgressPage.SUMMARY, state)
    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = PageSidePadding, end = PageSidePadding, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (report == null) return@LazyColumn
        items(keys.size, key = { keys[it] }) { index ->
            when (keys[index]) {
                ItemKey.QUICK_BODY -> BodyQuickCard(
                    weights = state.weights,
                    from = report.from,
                    today = report.to,
                    onLogWeight = { openLog(MeasureChoice.Weight) },
                    onLogMeasurement = { openLog(quickMeasureChoice(state.measurements)) },
                )
                ItemKey.EMPTY -> StatsEmptyCard()
                ItemKey.NOW -> WhatMattersNow(
                    state = state,
                    actions = actions,
                    onFrequency = { scope.launch { listState.animateScrollToItem(keys.indexOf(ItemKey.FREQUENCY).coerceAtLeast(0)) } },
                )
                ItemKey.FREQUENCY -> state.frequency?.let { FrequencySection(it, actions.onOpenCalendar) }
                ItemKey.HABIT -> state.habit?.let { HabitSection(it, report.to) }
                AnalysisCard.CARDIO.name -> CardioCard(report)
                AnalysisCard.PATTERNS.name -> report.patterns?.let { PatternsCard(it) }
                AnalysisCard.WORKLOAD.name -> report.workload?.let { WorkloadCard(it) }
                else -> Unit
            }
        }
    }
}

/** The label, then up to [MAX_SHOWN_FINDINGS] findings (or the "nothing needs your attention" line). */
@Composable
private fun WhatMattersNow(state: StatsUiState, actions: StatsActions, onFrequency: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(stringResource(R.string.overview_now_title))
        if (state.findings.isEmpty()) {
            Text(
                stringResource(R.string.overview_now_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.findings.take(MAX_SHOWN_FINDINGS).forEach { finding ->
                FindingCard(
                    finding,
                    onClick = {
                        when (val target = findingTarget(finding)) {
                            FindingTarget.Frequency -> onFrequency()
                            is FindingTarget.Analysis -> actions.onOpenCard(target.card)
                            is FindingTarget.Machine -> actions.onOpenMachine(target.id)
                        }
                    },
                )
            }
        }
    }
}

private const val MAX_SHOWN_FINDINGS = 3

/** The small caps label above a group of cards. */
@Composable
internal fun SectionLabel(text: String) {
    Text(
        text.uppercase(Locale.getDefault()),
        style = captionStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
