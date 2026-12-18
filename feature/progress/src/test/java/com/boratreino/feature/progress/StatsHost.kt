package com.boratreino.feature.progress

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.boratreino.core.ui.theme.BoraTreinoTheme

/** The app theme (light or dark, at a font scale) around a full-screen Stats page. */
@Composable
internal fun StatsScreenHost(dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
    BoraTreinoTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            Surface(Modifier.fillMaxSize()) { content() }
        }
    }
}

/** The Summary tab over [state], with its own list state. */
@Composable
internal fun SummaryHost(
    state: StatsUiState,
    actions: StatsActions = StatsActions(),
    dark: Boolean = false,
    fontScale: Float = 1f,
) {
    StatsScreenHost(dark, fontScale) {
        SummaryContent(state = state, actions = actions, listState = rememberLazyListState(), modifier = Modifier.fillMaxSize())
    }
}

/** The Muscles tab over [state], with its own list state. */
@Composable
internal fun MusclesHost(
    state: StatsUiState,
    actions: StatsActions = StatsActions(),
    dark: Boolean = false,
    fontScale: Float = 1f,
) {
    StatsScreenHost(dark, fontScale) {
        MusclesContent(state = state, actions = actions, listState = rememberLazyListState(), modifier = Modifier.fillMaxSize())
    }
}

/** The Strength tab over [state] and the exercise list's [progress], with its own list state. */
@Composable
internal fun StrengthHost(
    state: StatsUiState,
    actions: StatsActions = StatsActions(),
    progress: ProgressUiState = ProgressUiState(),
    dark: Boolean = false,
    fontScale: Float = 1f,
) {
    StatsScreenHost(dark, fontScale) {
        StrengthContent(
            state = state,
            actions = actions,
            progress = progress,
            listState = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** The Body tab over [state], with its own list state. */
@Composable
internal fun BodyHost(
    state: StatsUiState,
    actions: StatsActions = StatsActions(),
    dark: Boolean = false,
    fontScale: Float = 1f,
) {
    StatsScreenHost(dark, fontScale) {
        BodyContent(state = state, actions = actions, listState = rememberLazyListState(), modifier = Modifier.fillMaxSize())
    }
}

/** The tab [page] over [state], so a test can walk the four tabs with one host. */
@Composable
internal fun PageHost(
    page: ProgressPage,
    state: StatsUiState,
    actions: StatsActions = StatsActions(),
    progress: ProgressUiState = ProgressUiState(),
    dark: Boolean = false,
    fontScale: Float = 1f,
) {
    when (page) {
        ProgressPage.SUMMARY -> SummaryHost(state, actions, dark, fontScale)
        ProgressPage.MUSCLES -> MusclesHost(state, actions, dark, fontScale)
        ProgressPage.STRENGTH -> StrengthHost(state, actions, progress, dark, fontScale)
        ProgressPage.BODY -> BodyHost(state, actions, dark, fontScale)
    }
}

/** The app theme around one card, with the page's margin, so a card can be shot or tested alone. */
@Composable
internal fun StatsCardHost(dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
    StatsScreenHost(dark, fontScale) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) { content() }
    }
}
