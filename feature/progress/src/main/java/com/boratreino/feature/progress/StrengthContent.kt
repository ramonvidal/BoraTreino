package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/**
 * The Strength tab: recent records, who is going up or stalling, the exercise list (the first rows, then "See all"),
 * the trends, the rep ranges and the collapsed "Estimates" (strength per body weight, strength with body weight).
 * [progress] is the exercise list's state. Drawn from its state alone.
 */
@Composable
internal fun StrengthContent(
    state: StatsUiState,
    actions: StatsActions,
    progress: ProgressUiState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val report = state.report
    var estimatesOpen by rememberSaveable { mutableStateOf(false) }
    val keys = pageItemKeys(ProgressPage.STRENGTH, state, progress)
    LazyColumn(
        modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = PageSidePadding, end = PageSidePadding, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (report == null) return@LazyColumn
        items(keys.size, key = { keys[it] }) { index ->
            when (keys[index]) {
                ItemKey.EMPTY -> StatsEmptyCard()
                AnalysisCard.RECORDS.name -> RecordsCard(report, actions.onOpenMachine)
                ItemKey.STRENGTH_SUMMARY ->
                    StrengthSection(state.strengthSummary, state.period, report.to, actions.onOpenMachine)
                ItemKey.EXERCISES -> ExerciseListCard(progress, actions.onOpenMachine)
                AnalysisCard.TREND.name -> TrendSummaryCard(report.machineTrends, actions.onOpenMachine)
                AnalysisCard.REP_RANGES.name -> RepRangesCard(report)
                ItemKey.ESTIMATES -> EstimatesSection(
                    subtitle = stringResource(R.string.estimates_strength_hint),
                    expanded = estimatesOpen,
                    onToggle = { estimatesOpen = !estimatesOpen },
                ) {
                    val cards = estimateCardsOf(state, ProgressPage.STRENGTH)
                    if (AnalysisCard.RELATIVE_STRENGTH in cards) RelativeStrengthCard(state)
                    if (AnalysisCard.STRENGTH_VS_WEIGHT in cards) StrengthVsWeightCard(state)
                }
                else -> Unit
            }
        }
    }
}
