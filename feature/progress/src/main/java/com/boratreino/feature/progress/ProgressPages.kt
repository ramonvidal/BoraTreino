package com.boratreino.feature.progress

import com.boratreino.core.model.BodyInsightRules
import com.boratreino.core.model.StatsReport

/** The four tabs of Progress. The saved choice is the enum name; see [progressPageOf]. */
internal enum class ProgressPage { SUMMARY, MUSCLES, STRENGTH, BODY }

/**
 * The saved page name to a page. The names of the old two-page layout carry over ("OVERVIEW" is [ProgressPage.SUMMARY],
 * "EXERCISES" is [ProgressPage.STRENGTH]); an unknown name or null is [ProgressPage.SUMMARY].
 */
internal fun progressPageOf(name: String?): ProgressPage = when (name) {
    "OVERVIEW" -> ProgressPage.SUMMARY
    "EXERCISES" -> ProgressPage.STRENGTH
    else -> ProgressPage.entries.firstOrNull { it.name == name } ?: ProgressPage.SUMMARY
}

/** Pure: the tab that owns [card]. */
internal fun pageOf(card: AnalysisCard): ProgressPage = when (card) {
    AnalysisCard.CARDIO, AnalysisCard.PATTERNS, AnalysisCard.WORKLOAD -> ProgressPage.SUMMARY
    AnalysisCard.MUSCLE_SETS, AnalysisCard.BODY_MAP, AnalysisCard.MUSCLES, AnalysisCard.WEEKLY_VOLUME,
    AnalysisCard.BALANCE -> ProgressPage.MUSCLES
    AnalysisCard.RECORDS, AnalysisCard.TREND, AnalysisCard.REP_RANGES, AnalysisCard.STRENGTH_VS_WEIGHT,
    AnalysisCard.RELATIVE_STRENGTH -> ProgressPage.STRENGTH
    AnalysisCard.MEASUREMENTS, AnalysisCard.PROPORTIONS, AnalysisCard.BODY_COMPOSITION,
    AnalysisCard.ENERGY -> ProgressPage.BODY
}

/** The LazyColumn item keys that are not a card (a card's key is its [AnalysisCard] name, see [keyOf]). */
internal object ItemKey {
    const val EMPTY = "empty"
    const val QUICK_BODY = "quick-body"
    const val NOW = "now"
    const val FREQUENCY = "frequency"
    const val HABIT = "habit"
    const val STRENGTH_SUMMARY = "strength-summary"
    const val EXERCISES = "exercises"
    const val ESTIMATES = "estimates"
    const val WEIGHT = "weight"
    const val MEASURE_GRID = "measure-grid"
    const val MEASURE_DETAIL = "measure-detail"
}

/**
 * Pure: the list item key that shows [card]. The body map and the muscle list live inside the sets card, the
 * estimate cards inside the collapsible "Estimates" row, the measurements card under the tile grid.
 */
internal fun keyOf(card: AnalysisCard): String = when (card) {
    AnalysisCard.BODY_MAP, AnalysisCard.MUSCLES -> AnalysisCard.MUSCLE_SETS.name
    AnalysisCard.STRENGTH_VS_WEIGHT, AnalysisCard.RELATIVE_STRENGTH, AnalysisCard.BODY_COMPOSITION,
    AnalysisCard.ENERGY -> ItemKey.ESTIMATES
    AnalysisCard.MEASUREMENTS -> ItemKey.MEASURE_GRID
    else -> card.name
}

private val SummaryCards = listOf(AnalysisCard.CARDIO, AnalysisCard.PATTERNS, AnalysisCard.WORKLOAD)
private val MusclesCards = listOf(AnalysisCard.MUSCLE_SETS, AnalysisCard.WEEKLY_VOLUME, AnalysisCard.BALANCE)
private val StrengthCards = listOf(AnalysisCard.RECORDS, AnalysisCard.TREND, AnalysisCard.REP_RANGES)
private val StrengthEstimates = listOf(AnalysisCard.RELATIVE_STRENGTH, AnalysisCard.STRENGTH_VS_WEIGHT)
private val BodyCards = listOf(AnalysisCard.PROPORTIONS)
private val BodyEstimates = listOf(AnalysisCard.BODY_COMPOSITION, AnalysisCard.ENERGY)

/** Whether [card] has anything to show for [state] (a card shows only when it has data). */
private fun isPresent(card: AnalysisCard, state: StatsUiState, report: StatsReport): Boolean = when (card) {
    AnalysisCard.TREND -> report.machineTrends.isNotEmpty()
    AnalysisCard.WORKLOAD -> report.workload != null
    AnalysisCard.PATTERNS -> report.patterns != null
    AnalysisCard.BALANCE -> hasBalance(report.balance)
    AnalysisCard.RECORDS -> report.records.isNotEmpty()
    AnalysisCard.MUSCLE_SETS -> true
    AnalysisCard.BODY_MAP, AnalysisCard.MUSCLES -> BodyInsightRules.muscleDetailLoad(report).values.any { it > 0 }
    AnalysisCard.REP_RANGES -> report.repRanges.any { it.sets > 0 }
    AnalysisCard.WEEKLY_VOLUME -> report.muscleWeeks.any { it.volumeKg > 0 }
    AnalysisCard.STRENGTH_VS_WEIGHT -> hasStrengthChart(report)
    AnalysisCard.RELATIVE_STRENGTH -> hasRelativeStrength(state)
    AnalysisCard.ENERGY -> state.energy?.points?.isNotEmpty() == true
    AnalysisCard.CARDIO -> report.cardioBlocks.isNotEmpty()
    AnalysisCard.MEASUREMENTS -> true
    AnalysisCard.PROPORTIONS -> report.waistHip.isNotEmpty()
    AnalysisCard.BODY_COMPOSITION -> hasBodyComposition(state)
}

/**
 * Pure: the present cards of [page] in display order, the estimate cards (inside "Estimates") last. Empty with no
 * report. An empty period (no training) has no training cards; the Body tab does not depend on training.
 */
internal fun cardsOf(state: StatsUiState, page: ProgressPage): List<AnalysisCard> {
    val report = state.report ?: return emptyList()
    val candidates = when (page) {
        ProgressPage.SUMMARY -> SummaryCards
        ProgressPage.MUSCLES -> MusclesCards
        ProgressPage.STRENGTH -> StrengthCards + StrengthEstimates
        ProgressPage.BODY -> listOf(AnalysisCard.MEASUREMENTS) + BodyCards + BodyEstimates
    }
    val trainingFree = page == ProgressPage.BODY
    if (!trainingFree && report.isEmptyPeriod()) return emptyList()
    return candidates.filter { isPresent(it, state, report) }
}

/** Pure: the estimate cards of [page] that are present, in the order the "Estimates" row shows them. */
internal fun estimateCardsOf(state: StatsUiState, page: ProgressPage): List<AnalysisCard> {
    val estimates = when (page) {
        ProgressPage.STRENGTH -> StrengthEstimates
        ProgressPage.BODY -> BodyEstimates
        else -> return emptyList()
    }
    return cardsOf(state, page).filter { it in estimates }
}

/**
 * Pure: the LazyColumn item keys of [page] in display order; each tab draws exactly these, so the shell can find the
 * index to scroll to. [exercises] is the exercise list of the Strength tab; [measureDetail] is whether the Body tab
 * shows the measurements card under the tile grid. Empty while there is no report.
 */
internal fun pageItemKeys(
    page: ProgressPage,
    state: StatsUiState,
    exercises: ProgressUiState = ProgressUiState(),
    measureDetail: Boolean = false,
): List<String> {
    val report = state.report ?: return emptyList()
    val estimates = estimateCardsOf(state, page)
    val plain = cardsOf(state, page).filter { it !in estimates && it != AnalysisCard.MEASUREMENTS }
    val emptyPeriod = report.isEmptyPeriod()
    return when (page) {
        ProgressPage.SUMMARY -> summaryKeys(state, plain, emptyPeriod)
        ProgressPage.MUSCLES -> if (emptyPeriod) listOf(ItemKey.EMPTY) else plain.map { it.name }
        ProgressPage.STRENGTH -> strengthKeys(plain, estimates.isNotEmpty(), exercises, emptyPeriod)
        ProgressPage.BODY -> buildList {
            add(ItemKey.WEIGHT)
            add(ItemKey.MEASURE_GRID)
            if (measureDetail) add(ItemKey.MEASURE_DETAIL)
            addAll(plain.map { it.name })
            if (estimates.isNotEmpty()) add(ItemKey.ESTIMATES)
        }
    }
}

private fun summaryKeys(state: StatsUiState, plain: List<AnalysisCard>, emptyPeriod: Boolean): List<String> = buildList {
    add(ItemKey.QUICK_BODY)
    add(if (emptyPeriod) ItemKey.EMPTY else ItemKey.NOW)
    if (state.frequency != null) add(ItemKey.FREQUENCY)
    if (!emptyPeriod && state.habit != null) add(ItemKey.HABIT)
    addAll(plain.map { it.name })
}

private fun strengthKeys(
    plain: List<AnalysisCard>,
    hasEstimates: Boolean,
    exercises: ProgressUiState,
    emptyPeriod: Boolean,
): List<String> = buildList {
    if (emptyPeriod) {
        add(ItemKey.EMPTY)
    } else {
        if (AnalysisCard.RECORDS in plain) add(AnalysisCard.RECORDS.name)
        add(ItemKey.STRENGTH_SUMMARY)
    }
    if (exercises.machines.isNotEmpty()) add(ItemKey.EXERCISES)
    addAll(plain.filter { it != AnalysisCard.RECORDS }.map { it.name })
    if (hasEstimates) add(ItemKey.ESTIMATES)
}

/** Pure: the index of the item showing [card] in [page]'s list, or -1 when it is not shown. */
internal fun scrollIndexOf(
    card: AnalysisCard,
    state: StatsUiState,
    exercises: ProgressUiState = ProgressUiState(),
): Int = pageItemKeys(pageOf(card), state, exercises).indexOf(keyOf(card))
