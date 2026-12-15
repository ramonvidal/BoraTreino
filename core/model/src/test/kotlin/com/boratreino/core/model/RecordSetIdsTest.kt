package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** RecordRules.recordSetIds: which sets of a session set a record, against the earlier sets and the session's own. */
class RecordSetIdsTest {
    private val t0 = Instant.parse("2026-10-30T18:00:00Z")

    private fun set(
        id: Long,
        weightKg: Double?,
        reps: Int?,
        machineId: Long = 1L,
        position: Int = 0,
        sessionId: Long = 1L,
        at: Instant = t0.plusSeconds(id * 60),
    ) = WorkoutSet(
        id = id,
        sessionId = sessionId,
        machineId = machineId,
        position = position,
        weightKg = weightKg,
        reps = reps,
        seconds = null,
        calories = null,
        distanceM = null,
        loggedAt = at,
    )

    @Test
    fun `the first heavier set of a session is a record`() {
        val earlier = listOf(set(1, 120.0, 12, sessionId = 0L))
        val session = listOf(set(2, 125.0, 8, sessionId = 1L))

        assertEquals(setOf(2L), RecordRules.recordSetIds(session, earlier))
    }

    @Test
    fun `a later set heavier than the session's first heavier set is a record too`() {
        val earlier = listOf(set(1, 120.0, 12, sessionId = 0L))
        val session = listOf(
            set(2, 125.0, 8, position = 0, at = t0.plusSeconds(60)),
            set(3, 130.0, 6, position = 1, at = t0.plusSeconds(120)),
        )

        assertEquals(setOf(2L, 3L), RecordRules.recordSetIds(session, earlier))
    }

    @Test
    fun `a later set lighter than the session's heavier set is not a record`() {
        val earlier = listOf(set(1, 120.0, 12, sessionId = 0L))
        val session = listOf(
            set(2, 125.0, 8, position = 0, at = t0.plusSeconds(60)),
            set(3, 122.0, 10, position = 1, at = t0.plusSeconds(120)),
        )

        assertEquals(setOf(2L), RecordRules.recordSetIds(session, earlier))
    }

    @Test
    fun `an equal weight with equal reps is not a record`() {
        val earlier = listOf(set(1, 120.0, 12, sessionId = 0L))
        val session = listOf(set(2, 120.0, 12, sessionId = 1L))

        assertEquals(emptySet<Long>(), RecordRules.recordSetIds(session, earlier))
    }

    @Test
    fun `an equal weight with more reps is a record`() {
        val earlier = listOf(set(1, 120.0, 12, sessionId = 0L))
        val session = listOf(set(2, 120.0, 13, sessionId = 1L))

        assertEquals(setOf(2L), RecordRules.recordSetIds(session, earlier))
    }

    @Test
    fun `a set with no earlier set on its machine is not a record`() {
        val session = listOf(set(2, 120.0, 12, sessionId = 1L))

        assertEquals(emptySet<Long>(), RecordRules.recordSetIds(session, earlier = emptyList()))
    }

    @Test
    fun `earlier sets of other machines do not count`() {
        val earlier = listOf(
            set(1, 120.0, 12, machineId = 1L, sessionId = 0L),
            set(2, 200.0, 1, machineId = 2L, sessionId = 0L),
        )
        val session = listOf(
            set(3, 125.0, 8, machineId = 1L, sessionId = 1L),
            set(4, 150.0, 5, machineId = 2L, sessionId = 1L),
        )

        assertEquals(setOf(3L), RecordRules.recordSetIds(session, earlier))
    }

    @Test
    fun `the session's sets are compared in logged order, not list order`() {
        val earlier = listOf(set(1, 120.0, 12, sessionId = 0L))
        val session = listOf(
            set(2, 125.0, 8, position = 1, sessionId = 1L, at = t0.plusSeconds(120)),
            set(3, 130.0, 6, position = 0, sessionId = 1L, at = t0.plusSeconds(60)),
        )

        assertEquals(setOf(3L), RecordRules.recordSetIds(session, earlier))
    }

    @Test
    fun `an empty session has no records`() {
        val earlier = listOf(set(1, 120.0, 12, sessionId = 0L))

        assertEquals(emptySet<Long>(), RecordRules.recordSetIds(emptyList(), earlier))
    }
}
