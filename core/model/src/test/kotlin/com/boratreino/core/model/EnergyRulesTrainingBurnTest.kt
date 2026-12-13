package com.boratreino.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Gross and net training burn of a day, from the rules in the spec: STRENGTH_MET 4.0, net rounded to 10. */
class EnergyRulesTrainingBurnTest {
    private val today = LocalDate.of(2026, 11, 5)
    private val start = Instant.parse("2026-11-05T10:00:00Z")
    private val now = Instant.parse("2026-11-05T14:00:00Z")

    private val male = BodyProfile(Sex.MALE, birthYear = 1990, heightCm = 180, weightKg = 80.0)

    private fun session(id: Long = 1L, minutes: Long? = 60, startedAt: Instant = start) = Session(
        id = id,
        startedAt = startedAt,
        endedAt = minutes?.let { startedAt.plusSeconds(it * 60) },
        routineId = null,
        note = null,
    )

    private fun strength(type: SetType = SetType.NORMAL, id: Long = 1L) = WorkoutSet(
        id = id, sessionId = 1L, machineId = 1L, position = 0,
        weightKg = 50.0, reps = 10, seconds = null, calories = null, distanceM = null,
        loggedAt = start, type = type,
    )

    /** A cardio set logged at 11:00, when it ended; it began 10 min earlier. */
    private fun cardio(calories: Int?, id: Long = 2L, seconds: Int? = 600) = WorkoutSet(
        id = id, sessionId = 1L, machineId = 2L, position = 1,
        weightKg = null, reps = null, seconds = seconds, calories = calories, distanceM = null,
        loggedAt = start.plusSeconds(3600),
    )

    private fun sessionOf(vararg sets: WorkoutSet, minutes: Long? = 60) =
        SessionSets(session(minutes = minutes), sets.toList())

    private fun burnOf(profile: BodyProfile, vararg sessions: SessionSets, at: Instant = now) =
        EnergyRules.trainingBurn(profile, today, sessions.toList(), at)

    @Test
    fun `strength only gives gross at four times the weight and net at three times`() {
        // Gross: 4 * 80 * 1 h = 320. Net: 3 * 80 * 1 h = 240.
        val burn = burnOf(male, sessionOf(strength()))

        assertEquals(TrainingBurn(grossKcal = 320, netKcal = 240, strengthGrossKcal = 320, cardioGrossKcal = 0), burn)
    }

    @Test
    fun `strength gross follows the duration`() {
        // 2 h: gross 4 * 80 * 2 = 640, net 480.
        val burn = burnOf(male, sessionOf(strength(), minutes = 120))

        assertEquals(TrainingBurn(640, 480, 640, 0), burn)
    }

    @Test
    fun `strength gross uses the weight of the profile it is given`() {
        // A profile at 90 kg: gross 4 * 90 * 1 = 360, net 3 * 90 = 270.
        val burn = burnOf(male.copy(weightKg = 90.0), sessionOf(strength()))

        assertEquals(TrainingBurn(360, 270, 360, 0), burn)
    }

    @Test
    fun `cardio only counts its logged calories as gross`() {
        // Gross 100. Net 100 - 1750 / 1440 * 10 = 87.85, rounded to 90.
        val burn = burnOf(male, sessionOf(cardio(100)))

        assertEquals(TrainingBurn(grossKcal = 100, netKcal = 90, strengthGrossKcal = 0, cardioGrossKcal = 100), burn)
    }

    @Test
    fun `a longer cardio set is net of its own resting minutes`() {
        // Gross 300. Net 300 - 1750 / 1440 * 60 = 227.08, rounded to 230.
        val burn = burnOf(male, sessionOf(cardio(300, seconds = 3600)))

        assertEquals(TrainingBurn(300, 230, 0, 300), burn)
    }

    @Test
    fun `cardio without logged calories counts zero`() {
        val burn = burnOf(male, sessionOf(cardio(null)))

        assertEquals(TrainingBurn(0, 0, 0, 0), burn)
    }

    @Test
    fun `strength and cardio in one session are split in gross`() {
        // Strength gross 320, cardio gross 100: gross 420.
        // Net 240 + (100 - 1750 / 1440 * 10) = 327.85, rounded to 330.
        val burn = burnOf(male, sessionOf(strength(), cardio(100)))

        assertEquals(TrainingBurn(grossKcal = 420, netKcal = 330, strengthGrossKcal = 320, cardioGrossKcal = 100), burn)
    }

    @Test
    fun `sessions of one day add up`() {
        val burn = burnOf(male, sessionOf(strength()), sessionOf(cardio(100)))

        assertEquals(TrainingBurn(420, 330, 320, 100), burn)
    }

    @Test
    fun `warm-ups only is null`() {
        assertNull(burnOf(male, sessionOf(strength(SetType.WARMUP))))
    }

    @Test
    fun `no sessions is null`() {
        assertNull(burnOf(male))
    }

    @Test
    fun `an open session counts up to now`() {
        // Started 13:30, now 14:00: half an hour. Gross 4 * 80 * 0.5 = 160, net 120.
        val open = SessionSets(session(minutes = null, startedAt = now.minusSeconds(30 * 60)), listOf(strength()))

        assertEquals(TrainingBurn(160, 120, 160, 0), burnOf(male, open))
    }

    @Test
    fun `strength gross is capped at three hours`() {
        // 5 h closed session counts 3 h: gross 4 * 80 * 3 = 960, net 720.
        val burn = burnOf(male, sessionOf(strength(), minutes = 300))

        assertEquals(TrainingBurn(960, 720, 960, 0), burn)
    }

    @Test
    fun `a closed session with zero duration counts twenty minutes`() {
        // Gross 4 * 80 / 3 = 106.67, rounded to 110. Net 3 * 80 / 3 = 80.
        val burn = burnOf(male, sessionOf(strength(), minutes = 0))

        assertEquals(TrainingBurn(110, 80, 110, 0), burn)
    }

    @Test
    fun `gross is never below net`() {
        val cases = listOf(
            sessionOf(strength()),
            sessionOf(cardio(100)),
            sessionOf(cardio(20, seconds = 3600)),
            sessionOf(strength(), cardio(100)),
            sessionOf(strength(), minutes = 300),
        )
        for (case in cases) {
            val burn = burnOf(male, case)!!
            assertTrue("gross ${burn.grossKcal} below net ${burn.netKcal}", burn.grossKcal >= burn.netKcal)
        }
    }

    @Test
    fun `net is the net training burn rounded to ten`() {
        val sessions = arrayOf(sessionOf(strength(), cardio(100)))
        val exact = EnergyRules.trainingBurnKcal(male, today, sessions.toList(), now)

        val burn = burnOf(male, *sessions)!!

        assertEquals(0, burn.netKcal % 10)
        assertEquals(exact, burn.netKcal.toDouble(), 5.0)
    }

    @Test
    fun `strength and cardio gross add up to gross within rounding`() {
        val burn = burnOf(male, sessionOf(strength(), cardio(100)))!!

        assertTrue(kotlin.math.abs(burn.grossKcal - (burn.strengthGrossKcal + burn.cardioGrossKcal)) <= 10)
    }
}
