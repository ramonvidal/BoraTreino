package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The Muscles tab: sets per muscle group (bars or map, with how long ago each was trained), weekly volume and the balance
 * between opposites. Drawn from its state alone.
 */
@Composable
internal fun MusclesContent(
    state: StatsUiState,
    actions: StatsActions,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val report = state.report
    val keys = pageItemKeys(ProgressPage.MUSCLES, state)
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
                AnalysisCard.MUSCLE_SETS.name -> MuscleSetsCard(
                    report = report,
                    machineNames = state.machineNames,
                    onOpenMachine = actions.onOpenMachine,
                )
                AnalysisCard.WEEKLY_VOLUME.name -> WeeklyVolumeCard(report)
                AnalysisCard.BALANCE.name -> BalanceCard(report.balance)
                else -> Unit
            }
        }
    }
}
