package com.boratreino.feature.progress

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boratreino.core.data.HistoryRepository
import com.boratreino.core.data.MachineRepository
import com.boratreino.core.data.MeasurementRepository
import com.boratreino.core.data.RoutineRepository
import com.boratreino.core.data.StatsRepository
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.BodyProfile
import com.boratreino.core.model.MeasurementType
import com.boratreino.core.model.EnergyHistory
import com.boratreino.core.model.EnergyRules
import com.boratreino.core.model.FrequencyRules
import com.boratreino.core.model.InsightRules
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.OverviewRules
import com.boratreino.core.model.RotationProjection
import com.boratreino.core.model.RoutineWithItems
import com.boratreino.core.model.StatsPeriod
import com.boratreino.core.model.StrengthSummaryRules
import com.boratreino.core.model.ProjectedWorkout
import com.boratreino.core.model.WeightEntry
import com.boratreino.core.settings.BodySettings
import com.boratreino.core.settings.TrainingSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val PERIOD_KEY = "statsPeriod"
private const val ENERGY_MIN_DAYS = 28

private data class StatsInputs(
    val period: StatsPeriod,
    val goal: Int,
    val body: Pair<Double?, List<WeightEntry>>,
    val measurements: List<BodyMeasurement>,
    val profile: BodyProfile?,
)

/** What the Overview needs besides the report: training dates, machine groups, the plan and the next workout. */
private data class OverviewInputs(
    val trainingDates: Set<LocalDate>,
    val machineGroups: Map<Long, MuscleGroup>,
    val routines: List<RoutineWithItems>,
    val next: ProjectedWorkout?,
    val machineNames: Map<Long, String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    stats: StatsRepository,
    settings: TrainingSettings,
    private val body: BodySettings,
    private val savedState: SavedStateHandle,
    private val measurements: MeasurementRepository,
    private val history: HistoryRepository,
    machines: MachineRepository,
    routines: RoutineRepository,
    private val clock: Clock,
) : ViewModel() {

    private val firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek

    /** The next workout, built the way the Calendar does it. */
    private val plan: Flow<Pair<List<RoutineWithItems>, ProjectedWorkout?>> = combine(
        routines.observePlanned(),
        routines.observePlan(),
        routines.observeLastRoutineId(),
        history.observeDay(LocalDate.now(clock)),
    ) { plannedList, plan, lastRoutineId, todaySessions ->
        val today = LocalDate.now(clock)
        val next = RotationProjection.project(
            today = today,
            routines = plan.routines.map { it.routine },
            lastRoutineId = lastRoutineId,
            trainingDays = plan.plan.trainingDays,
            planned = plannedList.filter { !it.date.isBefore(today) },
            trainedToday = todaySessions.any { it.session.endedAt != null },
            // Today's routines already trained are not next; another of the day's workouts can be.
            doneToday = todaySessions.filter { it.session.endedAt != null }.mapNotNull { it.session.routineId }.toSet(),
        ).firstOrNull()
        plan.routines to next
    }

    private val overviewInputs: Flow<OverviewInputs> = combine(
        history.observeTrainingDates(),
        machines.observeMachines(includeArchived = true),
        plan,
    ) { dates, all, (planRoutines, next) ->
        OverviewInputs(dates, all.associate { it.id to it.muscleGroup }, planRoutines, next, all.associate { it.id to it.name })
    }

    // Kept as the enum's name in the saved state so the choice survives rotation and process death.
    private val period: StateFlow<StatsPeriod> = savedState.getStateFlow(PERIOD_KEY, StatsPeriod.FOUR_WEEKS.name)
        .map { name -> StatsPeriod.entries.firstOrNull { it.name == name } ?: StatsPeriod.FOUR_WEEKS }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StatsPeriod.FOUR_WEEKS)

    /** Latest weight entry's kg, else the profile's weight, plus the entries as stored. */
    private val bodyWeight: Flow<Pair<Double?, List<WeightEntry>>> =
        combine(body.profile, body.weights) { profile, weights ->
            (weights.firstOrNull()?.kg ?: profile?.weightKg) to weights
        }

    /**
     * The daily energy estimate over the report's period, at least the last 28 days so the 28-day average exists.
     * Null without a profile or when the estimate is switched off. The maths is EnergyRules.history.
     */
    private fun energy(reportFrom: LocalDate, reportTo: LocalDate): Flow<EnergyHistory?> {
        val from = minOf(reportFrom, reportTo.minusDays(ENERGY_MIN_DAYS - 1L))
        return combine(
            body.profile,
            body.showEnergyEstimate,
            body.weights,
            history.observeSessionSets(from, reportTo),
        ) { profile, show, weights, sessionsByDate ->
            if (profile == null || !show) return@combine null
            EnergyRules.history(profile, weights, sessionsByDate, from, reportTo, Instant.now(clock))
        }
    }

    internal val state: StateFlow<StatsUiState> = combine(
        period,
        settings.weeklyGoal,
        bodyWeight,
        measurements.observeAll(),
        body.profile,
    ) { period, goal, bodyPair, measured, profile -> StatsInputs(period, goal, bodyPair, measured, profile) }
        .combine(overviewInputs) { inputs, overview -> inputs to overview }
        .flatMapLatest { (inputs, overview) ->
            val (period, goal, bodyPair, measured, profile) = inputs
            stats.observeStats(period, goal).flatMapLatest { report ->
                energy(report.from, report.to).map { energy -> StatsUiState(
                    loaded = true,
                    period = period,
                    report = report,
                    weeklyGoal = goal,
                    bodyWeightKg = bodyPair.first,
                    profile = profile,
                    weights = bodyPair.second,
                    measurements = measured,
                    findings = InsightRules.findings(
                        report = report,
                        trainingDates = overview.trainingDates,
                        weeklyGoal = goal,
                        firstDayOfWeek = firstDayOfWeek,
                        routines = overview.routines,
                        machineGroups = overview.machineGroups,
                    ),
                    frequency = FrequencyRules.summary(overview.trainingDates, goal, report.to, firstDayOfWeek, overview.next),
                    strengthSummary = StrengthSummaryRules.summary(report),
                    body = OverviewRules.body(measured),
                    habit = OverviewRules.habit(report),
                    energy = energy,
                    machineNames = overview.machineNames,
                ) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    internal fun setPeriod(period: StatsPeriod) {
        savedState[PERIOD_KEY] = period.name
    }

    internal fun addMeasurement(date: LocalDate, type: MeasurementType, valueCm: Double) {
        viewModelScope.launch { measurements.add(date, type, valueCm) }
    }

    /** Saves [kg] as today's weight (one entry per day: today's is replaced). */
    internal fun addWeight(kg: Double) {
        viewModelScope.launch { body.addWeight(LocalDate.now(clock), kg) }
    }

    internal fun deleteWeight(date: LocalDate) {
        viewModelScope.launch { body.removeWeight(date) }
    }

    internal fun undoDeleteWeight(entry: WeightEntry) {
        viewModelScope.launch { body.addWeight(entry.date, entry.kg) }
    }

    internal fun deleteMeasurement(id: Long) {
        viewModelScope.launch { measurements.delete(id) }
    }

    internal fun undoDeleteMeasurement(measurement: BodyMeasurement) {
        viewModelScope.launch { measurements.restore(measurement) }
    }
}
