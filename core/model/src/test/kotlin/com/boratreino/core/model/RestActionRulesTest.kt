package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** The rest notification's "Log" action: the draft is the set "Log set" would log now. */
class RestActionRulesTest {
    private val t0: Instant = Instant.parse("2026-11-02T10:00:00Z")

    private fun set(
        id: Long,
        weightKg: Double?,
        reps: Int?,
        seconds: Int? = null,
        distanceM: Int? = null,
        type: SetType = SetType.NORMAL,
    ) = WorkoutSet(id, 1, 1, id.toInt(), weightKg, reps, seconds, null, distanceM, t0.plusSeconds(id), type)

    @Test
    fun `cardio gives no rest action even with working sets this session`() {
        val session = listOf(set(2, weightKg = null, reps = null, seconds = 600))

        assertNull(RestActionRules.nextDraft(emptyList(), session, MachineKind.CARDIO))
    }

    @Test
    fun `no sets this session gives no rest action`() {
        val lastTime = listOf(set(1, 80.0, 8))

        assertNull(RestActionRules.nextDraft(lastTime, emptyList(), MachineKind.WEIGHT_REPS))
    }

    @Test
    fun `warm-ups alone do not count as this session's working set`() {
        val session = listOf(set(2, 20.0, 15, type = SetType.WARMUP))

        assertNull(RestActionRules.nextDraft(listOf(set(1, 80.0, 8)), session, MachineKind.WEIGHT_REPS))
    }

    @Test
    fun `the draft is this session's last working set`() {
        val session = listOf(set(2, 40.0, 10), set(3, 42.5, 8))

        assertEquals(SetDraft(42.5, 8), RestActionRules.nextDraft(emptyList(), session, MachineKind.WEIGHT_REPS))
    }

    @Test
    fun `a warm-up logged after the working sets is skipped`() {
        val session = listOf(set(2, 40.0, 10), set(3, 20.0, 15, type = SetType.WARMUP))

        assertEquals(SetDraft(40.0, 10), RestActionRules.nextDraft(emptyList(), session, MachineKind.WEIGHT_REPS))
    }

    @Test
    fun `last time is ignored once this session has a working set`() {
        val lastTime = listOf(set(1, 99.0, 1))
        val session = listOf(set(2, 40.0, 10))

        assertEquals(SetDraft(40.0, 10), RestActionRules.nextDraft(lastTime, session, MachineKind.WEIGHT_REPS))
    }

    @Test
    fun `bodyweight reps keep the reps and the added weight`() {
        val session = listOf(set(2, 5.0, 12))

        assertEquals(SetDraft(5.0, 12), RestActionRules.nextDraft(emptyList(), session, MachineKind.BODYWEIGHT_REPS))
    }

    @Test
    fun `a weight and time set gives its seconds`() {
        val session = listOf(set(2, 20.0, reps = null, seconds = 45))

        assertEquals(
            SetDraft(20.0, 0, seconds = 45),
            RestActionRules.nextDraft(emptyList(), session, MachineKind.WEIGHT_TIME),
        )
    }

    @Test
    fun `a time set gives its seconds with no weight`() {
        val session = listOf(set(2, 0.0, reps = null, seconds = 60))

        assertEquals(SetDraft(0.0, 0, seconds = 60), RestActionRules.nextDraft(emptyList(), session, MachineKind.TIME))
    }

    @Test
    fun `a weight and distance set gives its metres`() {
        val session = listOf(set(2, 10.0, reps = null, distanceM = 500))

        assertEquals(
            SetDraft(10.0, 0, distanceM = 500),
            RestActionRules.nextDraft(emptyList(), session, MachineKind.WEIGHT_DISTANCE),
        )
    }
}
