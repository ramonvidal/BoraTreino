package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * The Progress tab: one fixed header (title, period pill, four tabs: Summary, Muscles, Strength, Body) above the
 * chosen tab. Each tab is its own list with its own scroll position; the period applies to all of them. A card that
 * lives on another tab (a finding's target) is opened with [StatsActions.onOpenCard]: the shell switches tab and scrolls.
 */
@Composable
internal fun ProgressShell(
    onOpenMachine: (machineId: Long) -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
    statsViewModel: StatsViewModel = hiltViewModel(),
    progressViewModel: ProgressViewModel = hiltViewModel(),
) {
    var chosen by rememberSaveable { mutableStateOf(ProgressPage.SUMMARY.name) }
    var anchor by rememberSaveable { mutableStateOf<String?>(null) }
    val page = progressPageOf(chosen)
    val stats by statsViewModel.state.collectAsStateWithLifecycle()
    val exercises by progressViewModel.state.collectAsStateWithLifecycle()
    val listStates = ProgressPage.entries.associateWith { rememberLazyListState() }
    val actions = remember(statsViewModel, onOpenMachine, onOpenCalendar) {
        StatsActions(
            onPeriod = statsViewModel::setPeriod,
            onOpenMachine = onOpenMachine,
            onAddMeasurement = statsViewModel::addMeasurement,
            onDeleteMeasurement = statsViewModel::deleteMeasurement,
            onUndoDeleteMeasurement = statsViewModel::undoDeleteMeasurement,
            onAddWeight = statsViewModel::addWeight,
            onDeleteWeight = statsViewModel::deleteWeight,
            onUndoDeleteWeight = statsViewModel::undoDeleteWeight,
            onOpenCard = { card ->
                chosen = pageOf(card).name
                anchor = card.name
            },
            onOpenCalendar = onOpenCalendar,
        )
    }
    val target = AnalysisCard.entries.firstOrNull { it.name == anchor }
    LaunchedEffect(target, page, stats.loaded, exercises.loaded) {
        if (target == null || pageOf(target) != page || !stats.loaded) return@LaunchedEffect
        val index = scrollIndexOf(target, stats, exercises)
        if (index >= 0) listStates.getValue(page).scrollToItem(index)
        anchor = null
    }
    // statusBarsPadding keeps the header clear of the status bar and consumes that inset, so the tabs' own lists do not add it again below it.
    Column(modifier.fillMaxSize().statusBarsPadding()) {
        ProgressHeader(
            page = page,
            onPage = { chosen = it.name },
            period = stats.period,
            onPeriod = actions.onPeriod,
        )
        val tabModifier = Modifier.weight(1f)
        val listState = listStates.getValue(page)
        when (page) {
            ProgressPage.SUMMARY -> SummaryContent(stats, actions, listState, tabModifier)
            ProgressPage.MUSCLES -> MusclesContent(stats, actions, listState, tabModifier)
            ProgressPage.STRENGTH -> StrengthContent(stats, actions, exercises, listState, tabModifier)
            ProgressPage.BODY -> BodyContent(stats, actions, listState, tabModifier)
        }
    }
}
