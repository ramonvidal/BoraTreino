package com.boratreino.feature.progress

import com.boratreino.core.model.Consistency
import com.boratreino.core.model.EnergyHistory
import com.boratreino.core.model.EnergyPoint
import com.boratreino.core.model.MachineEstimate
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.Muscle
import com.boratreino.core.model.MuscleDetailWeek
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.MuscleMachineWeek
import com.boratreino.core.model.MuscleRecency
import com.boratreino.core.model.MuscleWeek
import com.boratreino.core.model.Plateau
import com.boratreino.core.model.Record
import com.boratreino.core.model.RecordEvent
import com.boratreino.core.model.RepRange
import com.boratreino.core.model.RepRangeShare
import com.boratreino.core.model.SessionTimes
import com.boratreino.core.model.StatsPeriod
import com.boratreino.core.model.StatsReport
import com.boratreino.core.model.StrengthTrend
import com.boratreino.core.model.WeekStats
import java.time.LocalDate

/** Hand-made statistics reports for the Stats tests and screenshots. Today is 2 Nov 2026. */
internal object StatsSamples {
    val today: LocalDate = ProgressSamples.today

    /** First day of the first of the 13 blocks: 90 days before today, so the last block is 27 Oct to 2 Nov. */
    val from: LocalDate = today.minusDays(90)

    private val legsPress = ProgressSamples.machine(1, "Leg press", MuscleGroup.LEGS)
    private val benchPress = ProgressSamples.machine(2, "Bench press", MuscleGroup.CHEST)
    private val latPulldown = ProgressSamples.machine(3, "Lat pulldown", MuscleGroup.BACK)
    private val shoulderPress = ProgressSamples.machine(4, "Shoulder press", MuscleGroup.SHOULDERS)
    private val bicepCurl = ProgressSamples.machine(5, "Bicep curl", MuscleGroup.ARMS)
    val treadmill = ProgressSamples.machine(6, "Treadmill", MuscleGroup.CARDIO, MachineKind.CARDIO)

    /** Legs volume per week: sums to 12 400 kg ("12.4 t"). */
    private val legsVolume = listOf(800.0, 900.0, 1000.0, 1000.0, 1100.0, 1000.0, 900.0, 1000.0, 1000.0, 1100.0, 1000.0, 800.0, 800.0)

    /** Chest volume per week: sums to 8 200 kg ("8.2 t"). */
    private val chestVolume = List(12) { 600.0 } + 1000.0

    /** Back is trained in one week only: 850 kg (shown as "850 kg"). */
    private const val BACK_VOLUME = 850.0
    private const val BACK_WEEK = 6

    /** First day of block [i] (7 days each). */
    private fun weekStart(i: Int): LocalDate = from.plusWeeks(i.toLong())

    /**
     * The specific-muscle detail of [muscleWeeks] as the rules give it when no machine has library data: each group's
     * working sets are split equally over its muscles, direct only (no indirect sets in these samples).
     */
    fun detailOf(muscleWeeks: List<MuscleWeek>): List<MuscleDetailWeek> =
        muscleWeeks.flatMap { week ->
            val muscles = Muscle.ofGroup(week.muscleGroup)
            muscles.map { MuscleDetailWeek(week.weekStart, it, week.workingSets.toDouble() / muscles.size, 0.0) }
        }.sortedWith(compareBy({ it.weekStart }, { it.muscle }))

    private val fullMuscleWeeks: List<MuscleWeek> = (0 until 13).flatMap { i ->
        buildList {
            add(MuscleWeek(weekStart(i), MuscleGroup.LEGS, 10, legsVolume[i]))
            add(MuscleWeek(weekStart(i), MuscleGroup.CHEST, 8, chestVolume[i]))
            if (i == BACK_WEEK) add(MuscleWeek(weekStart(i), MuscleGroup.BACK, 6, BACK_VOLUME))
        }
    }

    /** Leg extension, a second legs exercise next to the Leg press. */
    private const val LEG_EXTENSION_ID = 9L

    /**
     * The same sets by exercise: legs 10 a week (Leg press 6, Leg extension 4), chest 8 (Bench press), and back 6 in
     * one week only (Lat pulldown). So every block has Legs 10 and Chest 8, and the 13 week average is Legs 10, Chest 8, Back 0.5.
     */
    private val fullMachineWeeks: List<MuscleMachineWeek> = (0 until 13).flatMap { i ->
        buildList {
            add(MuscleMachineWeek(weekStart(i), MuscleGroup.LEGS, legsPress.id, 6))
            add(MuscleMachineWeek(weekStart(i), MuscleGroup.LEGS, LEG_EXTENSION_ID, 4))
            add(MuscleMachineWeek(weekStart(i), MuscleGroup.CHEST, benchPress.id, 8))
            if (i == BACK_WEEK) add(MuscleMachineWeek(weekStart(i), MuscleGroup.BACK, latPulldown.id, 6))
        }
    }

    /** Exercise names by id, as the page hands them to the sets per muscle group card. */
    val machineNames: Map<Long, String> = mapOf(
        legsPress.id to "Leg press",
        benchPress.id to "Bench press",
        latPulldown.id to "Lat pulldown",
        shoulderPress.id to "Shoulder press",
        LEG_EXTENSION_ID to "Leg extension",
    )

    private val fullWeeks: List<WeekStats> = (0 until 13).map { i ->
        val volume = legsVolume[i] + chestVolume[i] + if (i == BACK_WEEK) BACK_VOLUME else 0.0
        val sets = 18 + if (i == BACK_WEEK) 6 else 0
        // Weeks 3 and 9 are missed (1 day); a few weeks hit 4 days.
        val days = when (i) {
            3, 9 -> 1
            2, 5, 8, 12 -> 4
            else -> 3
        }
        WeekStats(weekStart(i), sessions = days, trainingDays = days, workingSets = sets, volumeKg = volume)
    }

    /** Every group in enum order; CARDIO was never trained. */
    private val recency: List<MuscleRecency> = listOf(
        MuscleRecency(MuscleGroup.LEGS, today, 0),
        MuscleRecency(MuscleGroup.CHEST, today.minusDays(2), 2),
        MuscleRecency(MuscleGroup.BACK, today.minusDays(5), 5),
        MuscleRecency(MuscleGroup.SHOULDERS, today.minusDays(9), 9),
        MuscleRecency(MuscleGroup.ARMS, today.minusDays(1), 1),
        MuscleRecency(MuscleGroup.CORE, today.minusDays(30), 30),
        MuscleRecency(MuscleGroup.CARDIO, null, null),
    )

    private val consistency = Consistency(
        weeksCounted = 13,
        weeksMetGoal = 9,
        goal = 4,
        sessionsPerWeek = 2.8,
        bestWeekStart = LocalDate.of(2026, 10, 13),
        bestWeekTrainingDays = 4,
    )

    val strength: List<StrengthTrend> = listOf(
        StrengthTrend(benchPress, before = 60.0, after = 66.0, changeKg = 6.0, changePercent = 10.0),
        StrengthTrend(legsPress, before = 95.0, after = 100.0, changeKg = 5.0, changePercent = 5.3),
        StrengthTrend(latPulldown, before = 70.0, after = 70.0, changeKg = 0.0, changePercent = 0.0),
    )

    val plateaus: List<Plateau> = listOf(Plateau(latPulldown, sessionsWithoutImprovement = 5, bestEstimate = 70.0))

    val records: List<RecordEvent> = listOf(
        RecordEvent(legsPress, LocalDate.of(2026, 10, 30), Record.HeaviestWeight(100.0)),
        RecordEvent(shoulderPress, LocalDate.of(2026, 10, 26), Record.MostReps(weightKg = 40.0, reps = 12)),
        RecordEvent(benchPress, LocalDate.of(2026, 10, 19), Record.HeaviestWeight(60.0)),
        RecordEvent(bicepCurl, LocalDate.of(2026, 10, 5), Record.MostReps(weightKg = 20.0, reps = 15)),
        RecordEvent(latPulldown, LocalDate.of(2026, 9, 14), Record.HeaviestWeight(65.0)),
    )

    val repRanges: List<RepRangeShare> = listOf(
        RepRangeShare(RepRange.R1_5, 12, 10.0),
        RepRangeShare(RepRange.R6_8, 36, 30.0),
        RepRangeShare(RepRange.R9_12, 54, 45.0),
        RepRangeShare(RepRange.R13_PLUS, 18, 15.0),
    )

    val noRepRanges: List<RepRangeShare> = RepRange.entries.map { RepRangeShare(it, 0, 0.0) }

    /** 13 weeks, three muscle groups with volume, strength trends with a plateau, 5 records. */
    val full = StatsReport(
        period = StatsPeriod.THREE_MONTHS,
        from = from,
        to = today,
        weeks = fullWeeks,
        muscleWeeks = fullMuscleWeeks,
        detailWeeks = detailOf(fullMuscleWeeks),
        recency = recency,
        consistency = consistency,
        strength = strength,
        overallStrengthPercent = 6.4,
        records = records,
        plateaus = plateaus,
        repRanges = repRanges,
        times = SessionTimes(sessionsCounted = 30, averageMinutes = 62, averageMinutesBetweenSets = 3.1),
        muscleMachineWeeks = fullMachineWeeks,
    )

    /** [full] with the strength trends by exercise, which give the Highlights section its Trend card. */
    val fullWithTrends: StatsReport = full.copy(machineTrends = Phase46Samples.machineTrends)

    /** The four blocks of the four week period (from 6 Oct), nothing logged. */
    private val fourWeeksFrom: LocalDate = today.minusDays(27)

    private fun emptyWeeks(count: Int) = (0 until count).map { WeekStats(fourWeeksFrom.plusWeeks(it.toLong()), 0, 0, 0, 0.0) }

    private val neverRecency = MuscleGroup.entries.map { MuscleRecency(it, null, null) }

    /** Nothing logged in the period. */
    val empty = StatsReport(
        period = StatsPeriod.FOUR_WEEKS,
        from = fourWeeksFrom,
        to = today,
        weeks = emptyWeeks(4),
        muscleWeeks = emptyList(),
        recency = neverRecency,
        consistency = Consistency(4, 0, 4, 0.0, null, 0),
        strength = emptyList(),
        overallStrengthPercent = null,
        records = emptyList(),
        plateaus = emptyList(),
        repRanges = noRepRanges,
        times = SessionTimes(0, null, null),
    )

    /** Only cardio sessions: sessions and training days but no working (strength) sets. */
    val cardioOnly = StatsReport(
        period = StatsPeriod.FOUR_WEEKS,
        from = fourWeeksFrom,
        to = today,
        weeks = (0 until 4).map { WeekStats(fourWeeksFrom.plusWeeks(it.toLong()), sessions = 2, trainingDays = 2, workingSets = 0, volumeKg = 0.0) },
        muscleWeeks = emptyList(),
        recency = MuscleGroup.entries.map { if (it == MuscleGroup.CARDIO) MuscleRecency(it, today.minusDays(1), 1) else MuscleRecency(it, null, null) },
        consistency = Consistency(4, 0, 4, 2.0, LocalDate.of(2026, 10, 20), 2),
        strength = emptyList(),
        overallStrengthPercent = null,
        records = emptyList(),
        plateaus = emptyList(),
        repRanges = noRepRanges,
        times = SessionTimes(8, 40, null),
    )

    /** The one block of the last seven days: 27 Oct to 2 Nov. */
    private val oneWeekFrom: LocalDate = today.minusDays(6)

    private val oneWeekMachineWeeks = listOf(
        MuscleMachineWeek(oneWeekFrom, MuscleGroup.LEGS, legsPress.id, 5),
        MuscleMachineWeek(oneWeekFrom, MuscleGroup.CHEST, benchPress.id, 6),
    )

    private val oneWeekMuscleWeeks = listOf(
        MuscleWeek(oneWeekFrom, MuscleGroup.LEGS, 5, 4_800.0),
        MuscleWeek(oneWeekFrom, MuscleGroup.CHEST, 6, 3_000.0),
    )

    /**
     * The last seven days: the one block starts six days before today. Four sessions on four days, this block's
     * estimates and records only, no strength trend and no strength index. The plateau is the whole history's.
     */
    val oneWeek = StatsReport(
        period = StatsPeriod.ONE_WEEK,
        from = oneWeekFrom,
        to = today,
        weeks = listOf(WeekStats(oneWeekFrom, sessions = 4, trainingDays = 4, workingSets = 11, volumeKg = 7_800.0)),
        muscleWeeks = oneWeekMuscleWeeks,
        muscleMachineWeeks = oneWeekMachineWeeks,
        detailWeeks = detailOf(oneWeekMuscleWeeks),
        recency = recency,
        consistency = Consistency(
            weeksCounted = 1,
            weeksMetGoal = 1,
            goal = 4,
            sessionsPerWeek = 4.0,
            bestWeekStart = oneWeekFrom,
            bestWeekTrainingDays = 4,
        ),
        strength = emptyList(),
        overallStrengthPercent = null,
        records = listOf(RecordEvent(legsPress, today, Record.HeaviestWeight(120.0))),
        plateaus = plateaus,
        repRanges = listOf(
            RepRangeShare(RepRange.R1_5, 0, 0.0),
            RepRangeShare(RepRange.R6_8, 4, 36.4),
            RepRangeShare(RepRange.R9_12, 7, 63.6),
            RepRangeShare(RepRange.R13_PLUS, 0, 0.0),
        ),
        times = SessionTimes(sessionsCounted = 4, averageMinutes = 58, averageMinutesBetweenSets = 2.9),
        strengthNow = listOf(MachineEstimate(legsPress, 120.0), MachineEstimate(benchPress, 96.0)),
        strengthIndex = emptyList(),
    )

    /** The last seven days with nothing logged yet. */
    val oneWeekEmpty = StatsReport(
        period = StatsPeriod.ONE_WEEK,
        from = oneWeekFrom,
        to = today,
        weeks = listOf(WeekStats(oneWeekFrom, 0, 0, 0, 0.0)),
        muscleWeeks = emptyList(),
        recency = neverRecency,
        consistency = Consistency(1, 0, 4, 0.0, null, 0),
        strength = emptyList(),
        overallStrengthPercent = null,
        records = emptyList(),
        plateaus = emptyList(),
        repRanges = noRepRanges,
        times = SessionTimes(0, null, null),
    )

    /**
     * 28 days ending today: rest days at 2,100 kcal, the last three days trained at 2,340 kcal (240 kcal of training).
     * Last 7 days: (4 * 2100 + 3 * 2340) / 7 = 2202.9 -> 2200; last 28 days: (25 * 2100 + 3 * 2340) / 28 = 2125.7 -> 2130.
     */
    val energyHistory = EnergyHistory(
        points = (0 until 28).map { i ->
            val trained = i >= 25
            EnergyPoint(
                date = today.minusDays(27L - i),
                kcal = if (trained) 2340 else 2100,
                burnKcal = if (trained) 240 else 0,
                trained = trained,
            )
        },
        last7AverageKcal = 2200,
        last28AverageKcal = 2130,
        averageBurnKcal = 240,
        trainedDays = 3,
    )

    fun state(
        report: StatsReport = full,
        period: StatsPeriod = report.period,
        energy: EnergyHistory? = energyHistory,
    ) = StatsUiState(
        loaded = true,
        period = period,
        report = report,
        weeklyGoal = 4,
        energy = energy,
        machineNames = machineNames,
    )
}
