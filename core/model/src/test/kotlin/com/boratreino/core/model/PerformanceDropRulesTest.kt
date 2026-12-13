package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The fatigue finding ("Performance dropped this week"): several machines whose best estimate this week is at least
 * 5 % below their three sessions before the window. "Today" is Wednesday 2026-11-11; the window is 5..11 November.
 */
class PerformanceDropRulesTest {
    private val today = LocalDate.of(2026, 11, 11)

    private fun d(month: Int, day: Int): LocalDate = LocalDate.of(2026, month, day)

    private fun machine(id: Long, name: String = "Machine $id", archived: Boolean = false) =
        Machine(id, name, MuscleGroup.CHEST, MachineKind.WEIGHT_REPS, 2.5, null, null, archived)

    private fun point(date: LocalDate, value: Double) = SessionPoint(
        sessionId = date.toEpochDay(),
        date = date,
        value = value,
        topSet = WorkoutSet(
            id = date.toEpochDay(),
            sessionId = date.toEpochDay(),
            machineId = 1,
            position = 0,
            weightKg = value,
            reps = 5,
            seconds = null,
            calories = null,
            distanceM = null,
            loggedAt = date.atStartOfDay(ZoneOffset.UTC).toInstant(),
        ),
        setCount = 3,
    )

    /** One session per entry of [baseline] (ten days apart, all before the window) and one per entry of [window]. */
    private fun series(
        id: Long,
        baseline: List<Double>,
        window: List<Double>,
        archived: Boolean = false,
        name: String = "Machine $id",
    ): MachineSeries {
        val before = baseline.mapIndexed { i, v -> point(d(10, 20).plusDays(2L * i), v) }
        val inWindow = window.mapIndexed { i, v -> point(d(11, 5 + i), v) }
        return MachineSeries(machine(id, name, archived), before + inWindow)
    }

    /** Three sessions at 100 before the window, and this week's best at [recent]. */
    private fun dropped(id: Long, recent: Double = 90.0, name: String = "Machine $id") =
        series(id, listOf(100.0, 100.0, 100.0), listOf(recent), name = name)

    private fun steady(id: Long) = series(id, listOf(100.0, 100.0, 100.0), listOf(100.0))

    private fun fire(vararg machines: MachineSeries): Finding.PerformanceDrop? =
        InsightRules.performanceDrop(machines.toList(), today)

    // Firing

    @Test
    fun `three dropped machines out of five trained fire the finding`() {
        val result = fire(dropped(1), dropped(2), dropped(3), steady(4), steady(5))

        assertEquals(
            Finding.PerformanceDrop(listOf(machine(1), machine(2), machine(3)), days = 7),
            result,
        )
    }

    @Test
    fun `the finding lists its machines by drop size, biggest first`() {
        val result = fire(
            dropped(1, recent = 90.0, name = "Leg press"),
            dropped(2, recent = 85.0, name = "Row"),
            dropped(3, recent = 92.0, name = "Press"),
            steady(4),
        )

        assertEquals(listOf("Row", "Leg press", "Press"), result?.machines?.map { it.name })
    }

    @Test
    fun `the window is seven days`() {
        assertEquals(7, InsightRules.WINDOW_DAYS)
        assertEquals(7, fire(dropped(1), dropped(2), dropped(3)).let { it?.days })
    }

    @Test
    fun `three dropped machines fire even when that is just over 40 percent of seven trained`() {
        val result = fire(dropped(1), dropped(2), dropped(3), steady(4), steady(5), steady(6), steady(7))

        assertEquals(setOf(1L, 2L, 3L), result?.machines?.map { it.id }?.toSet())
    }

    @Test
    fun `four dropped machines out of ten trained fire at exactly 40 percent`() {
        val trained = listOf(dropped(1), dropped(2), dropped(3), dropped(4)) + (5L..10L).map { steady(it) }

        assertEquals(4, InsightRules.performanceDrop(trained, today)?.machines?.size)
    }

    // Not firing

    @Test
    fun `two dropped machines do not fire the finding`() {
        assertNull(fire(dropped(1), dropped(2), steady(3), steady(4), steady(5)))
    }

    @Test
    fun `three dropped machines out of eight trained are under the 40 percent share`() {
        val trained = listOf(dropped(1), dropped(2), dropped(3)) + (4L..8L).map { steady(it) }

        assertNull(InsightRules.performanceDrop(trained, today))
    }

    @Test
    fun `no machine trained this week gives no finding`() {
        val oldOnly = MachineSeries(machine(1), listOf(point(d(10, 20), 100.0), point(d(10, 22), 100.0)))

        assertNull(fire(oldOnly, MachineSeries(machine(2), emptyList())))
    }

    @Test
    fun `an archived machine does not count as dropped or as trained`() {
        val archived = series(3, listOf(100.0, 100.0, 100.0), listOf(80.0), archived = true)

        assertNull(fire(dropped(1), dropped(2), archived, steady(4)))
    }

    @Test
    fun `a machine not trained this week does not count against the share`() {
        val oldOnly = MachineSeries(machine(4), listOf(point(d(10, 20), 100.0), point(d(10, 22), 100.0)))
        val lotsOfOld = (4L..8L).map { id -> MachineSeries(machine(id), listOf(point(d(10, 20), 100.0))) }

        val result = InsightRules.performanceDrop(listOf(dropped(1), dropped(2), dropped(3)) + lotsOfOld, today)

        assertEquals(3, result?.machines?.size)
        assertNull(fire(oldOnly, dropped(1), dropped(2)))
    }

    // Baseline and the 5 % threshold

    @Test
    fun `a machine needs three sessions before the window`() {
        val twoBaseline = series(3, listOf(100.0, 100.0), listOf(70.0))

        assertNull(fire(dropped(1), dropped(2), twoBaseline, steady(4), steady(5)))
    }

    @Test
    fun `with three sessions before the window the machine with two is still left out`() {
        val twoBaseline = series(3, listOf(100.0, 100.0), listOf(70.0))

        val result = fire(dropped(1), dropped(2), dropped(6), twoBaseline, steady(4), steady(5))

        assertEquals(setOf(1L, 2L, 6L), result?.machines?.map { it.id }?.toSet())
    }

    @Test
    fun `a drop of exactly 5 percent counts`() {
        assertEquals(3, fire(dropped(1, 95.0), dropped(2, 95.0), dropped(3, 95.0), steady(4))?.machines?.size)
    }

    @Test
    fun `a drop of just under 5 percent does not count`() {
        assertNull(fire(dropped(1, 95.1), dropped(2, 95.1), dropped(3, 95.1), steady(4), steady(5)))
    }

    @Test
    fun `the best session of the window is the one compared`() {
        val lowThenBest = series(1, listOf(100.0, 100.0, 100.0), listOf(80.0, 96.0))

        assertNull(fire(lowThenBest, dropped(2), dropped(3), steady(4), steady(5)))
    }

    @Test
    fun `the usual level is the mean of the three sessions before the window`() {
        // Mean of 100, 90 and 110 is 100, so 95 is exactly 5 % below the usual level.
        val uneven = { id: Long -> series(id, listOf(100.0, 90.0, 110.0), listOf(95.0)) }

        assertEquals(3, fire(uneven(1), uneven(2), uneven(3), steady(4))?.machines?.size)
    }

    // Suspicious jumps (through the report overload)

    private fun report(history: List<MachineSeries>, jumps: List<SuspiciousJump> = emptyList()): StatsReport =
        StatsReport(
            period = StatsPeriod.FOUR_WEEKS,
            from = today.minusDays(27),
            to = today,
            weeks = emptyList(),
            muscleWeeks = emptyList(),
            recency = emptyList(),
            consistency = Consistency(4, 0, 3, 0.0, null, 0),
            strength = emptyList(),
            overallStrengthPercent = null,
            records = emptyList(),
            plateaus = emptyList(),
            repRanges = emptyList(),
            times = SessionTimes(0, null, null),
            oneRmHistory = history,
            suspiciousJumps = jumps,
            recentGroupSets = RecentGroupSets(0, emptyMap()),
        )

    @Test
    fun `a machine flagged as a suspicious jump is left out of the drop`() {
        val flagged = machine(3)
        val jump = SuspiciousJump(flagged, d(11, 1), d(11, 6), 50.0, 120.0)
        val history = listOf(dropped(1), dropped(2), dropped(3), steady(4), steady(5))

        assertNull(InsightRules.performanceDrop(report(history, listOf(jump))))
        assertEquals(3, InsightRules.performanceDrop(report(history)).let { it?.machines?.size })
    }

    // findings(): order and the three-finding limit

    private val frequencyDates: Set<LocalDate> =
        (0 until 3).map { d(9, 28).plusDays(it.toLong()) }.toSet() +
            (0 until 3).map { d(10, 5).plusDays(it.toLong()) }.toSet() +
            (0 until 3).map { d(10, 12).plusDays(it.toLong()) }.toSet() +
            (0 until 3).map { d(10, 19).plusDays(it.toLong()) }.toSet() +
            setOf(d(10, 26), d(11, 2))

    private val lowArms = RecentGroupSets(weeks = 2, setsPerWeek = mapOf(MuscleGroup.ARMS to 4.0))

    /** Three dropped machines, a steady one and a stalled one (best at the start, flat since). */
    private fun findingsReport(): StatsReport {
        val stalled = series(5, listOf(100.0, 100.0, 100.0), listOf(100.0))
        return report(listOf(dropped(1), dropped(2), dropped(3), steady(4), stalled)).copy(recentGroupSets = lowArms)
    }

    @Test
    fun `the performance drop comes after the frequency drop and before low volume`() {
        val findings = InsightRules.findings(
            report = findingsReport(),
            trainingDates = frequencyDates,
            weeklyGoal = 3,
            firstDayOfWeek = DayOfWeek.MONDAY,
            routines = emptyList(),
            machineGroups = emptyMap(),
        )

        assertEquals(
            listOf(
                Finding.FrequencyDrop::class.java,
                Finding.PerformanceDrop::class.java,
                Finding.LowVolume::class.java,
            ),
            findings.map { it.javaClass },
        )
    }

    @Test
    fun `without a frequency drop the performance drop comes first and the stall is cut off`() {
        val findings = InsightRules.findings(
            report = findingsReport(),
            trainingDates = emptySet(),
            weeklyGoal = 3,
            firstDayOfWeek = DayOfWeek.MONDAY,
            routines = emptyList(),
            machineGroups = emptyMap(),
        )

        assertEquals(
            listOf(
                Finding.PerformanceDrop::class.java,
                Finding.LowVolume::class.java,
                Finding.Stalled::class.java,
            ),
            findings.map { it.javaClass },
        )
    }
}
