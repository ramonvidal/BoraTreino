package com.boratreino.feature.progress

import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.BodySnapshot
import com.boratreino.core.model.EnergyHistory
import com.boratreino.core.model.Finding
import com.boratreino.core.model.FrequencySummary
import com.boratreino.core.model.HabitSummary
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.StatsPeriod
import com.boratreino.core.model.StatsReport
import com.boratreino.core.model.StrengthSummary
import com.boratreino.core.model.WeightEntry
import java.time.LocalDate

/** Everything the Summary, Muscles, Strength and Body tabs show. [loaded] false (no [report] yet) draws a blank body. */
internal data class StatsUiState(
    val loaded: Boolean = false,
    val period: StatsPeriod = StatsPeriod.FOUR_WEEKS,
    val report: StatsReport? = null,
    val weeklyGoal: Int = 4,
    /** Latest weight entry's kg, else the profile's weight; null when neither exists. */
    val bodyWeightKg: Double? = null,
    /** The body profile from Settings; null until it is filled in. */
    val profile: BodyProfile? = null,
    /** Weight entries, newest first as stored. */
    val weights: List<WeightEntry> = emptyList(),
    /** Body measurements, newest date first as stored. */
    val measurements: List<BodyMeasurement> = emptyList(),
    val findings: List<Finding> = emptyList(),
    val frequency: FrequencySummary? = null,
    val strengthSummary: StrengthSummary = StrengthSummary.EMPTY,
    val body: BodySnapshot = BodySnapshot(emptyList(), null, false),
    val habit: HabitSummary? = null,
    /** Daily energy estimate; null without a body profile or when the estimate is switched off. */
    val energy: EnergyHistory? = null,
    /** Machine names by id (archived ones too), for the exercises under each muscle group's sets. */
    val machineNames: Map<Long, String> = emptyMap(),
)

/** The cards the tabs show; also what a finding or a tap asks the shell to scroll to. */
internal enum class AnalysisCard {
    TREND, WORKLOAD, PATTERNS, BALANCE, RECORDS, REP_RANGES, STRENGTH_VS_WEIGHT, RELATIVE_STRENGTH,
    MUSCLE_SETS, BODY_MAP, MUSCLES, WEEKLY_VOLUME, ENERGY, CARDIO,
    MEASUREMENTS, PROPORTIONS, BODY_COMPOSITION,
}

/** What the four tabs can ask for. */
internal data class StatsActions(
    val onPeriod: (StatsPeriod) -> Unit = {},
    val onOpenMachine: (Long) -> Unit = {},
    val onAddMeasurement: (LocalDate, MeasurementType, Double) -> Unit = { _, _, _ -> },
    val onDeleteMeasurement: (Long) -> Unit = {},
    val onUndoDeleteMeasurement: (BodyMeasurement) -> Unit = {},
    /** Saves today's weight in kg; today's entry is replaced. */
    val onAddWeight: (Double) -> Unit = {},
    val onDeleteWeight: (LocalDate) -> Unit = {},
    val onUndoDeleteWeight: (WeightEntry) -> Unit = {},
    /** Switches to the tab that owns [card] (see [pageOf]) and scrolls to it. */
    val onOpenCard: (AnalysisCard) -> Unit = {},
    /** Opens the Calendar tab through :app. */
    val onOpenCalendar: () -> Unit = {},
)
