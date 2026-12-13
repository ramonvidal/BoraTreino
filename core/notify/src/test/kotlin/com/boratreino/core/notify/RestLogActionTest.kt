package com.boratreino.core.notify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Machine
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MachineLog
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.SetDraft
import com.boratreino.core.model.SetType
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.testing.StubTrainingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

/**
 * What the rest notification's "Log ..." action logs and how it reads. The action's receiver is not tested here
 * (it reaches its dependencies through Hilt); its set comes from this same rule.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RestLogActionTest {
    private val context = RuntimeEnvironment.getApplication()
    private val loggedAt: Instant = Instant.parse("2026-11-02T18:00:00Z")

    @Test
    fun `there is nothing to log when the machine has no log`() = runTest {
        val next = RestLogAction.next(StubTrainingRepository(), machineId = 7L)

        assertNull(next)
    }

    @Test
    fun `the set logged is this session's last working set, not the last time's`() = runTest {
        val log = logOf(
            kind = MachineKind.WEIGHT_REPS,
            lastTime = listOf(set(weightKg = 30.0, reps = 10)),
            thisSession = listOf(set(weightKg = 40.0, reps = 8)),
        )

        val next = RestLogAction.next(LogTraining(log), machineId = 7L)

        assertEquals(SetDraft(weightKg = 40.0, reps = 8), next?.draft)
    }

    @Test
    fun `a warm-up is never the set logged`() = runTest {
        val log = logOf(
            kind = MachineKind.WEIGHT_REPS,
            thisSession = listOf(
                set(weightKg = 40.0, reps = 8),
                set(weightKg = 20.0, reps = 15, type = SetType.WARMUP),
            ),
        )

        val next = RestLogAction.next(LogTraining(log), machineId = 7L)

        assertEquals(SetDraft(weightKg = 40.0, reps = 8), next?.draft)
    }

    @Test
    fun `there is nothing to log before this session has a working set`() = runTest {
        val log = logOf(
            kind = MachineKind.WEIGHT_REPS,
            lastTime = listOf(set(weightKg = 30.0, reps = 10)),
            thisSession = emptyList(),
        )

        assertNull(RestLogAction.next(LogTraining(log), machineId = 7L))
    }

    @Test
    fun `there is nothing to log for cardio`() = runTest {
        val log = logOf(
            kind = MachineKind.CARDIO,
            thisSession = listOf(set(weightKg = 0.0, reps = null)),
        )

        assertNull(RestLogAction.next(LogTraining(log), machineId = 7L))
    }

    @Test
    fun `the label reads Log with the set to log`() = runTest {
        val log = logOf(kind = MachineKind.WEIGHT_REPS, thisSession = listOf(set(weightKg = 40.0, reps = 8)))

        val label = RestLogAction.label(context, LogTraining(log), machineId = 7L)

        assertEquals("Log 40 kg × 8", label)
    }

    @Test
    fun `the label is null when there is nothing to log`() = runTest {
        assertNull(RestLogAction.label(context, StubTrainingRepository(), machineId = 7L))
    }

    @Test
    fun `a loaded reps set reads as weight times reps`() {
        val text = RestLogAction.format(context, MachineKind.WEIGHT_REPS, SetDraft(weightKg = 47.5, reps = 12))

        assertEquals("47.5 kg × 12", text)
    }

    @Test
    fun `a bodyweight reps set with no load reads as reps only`() {
        assertEquals("1 rep", RestLogAction.format(context, MachineKind.BODYWEIGHT_REPS, SetDraft(weightKg = 0.0, reps = 1)))
        assertEquals("12 reps", RestLogAction.format(context, MachineKind.BODYWEIGHT_REPS, SetDraft(weightKg = 0.0, reps = 12)))
    }

    @Test
    fun `a loaded seconds set reads as weight and seconds`() {
        val text = RestLogAction.format(
            context,
            MachineKind.WEIGHT_TIME,
            SetDraft(weightKg = 20.0, reps = 0, seconds = 45),
        )

        assertEquals("20 kg · 45 s", text)
    }

    @Test
    fun `a seconds set with no load reads as seconds only`() {
        val text = RestLogAction.format(context, MachineKind.TIME, SetDraft(weightKg = 0.0, reps = 0, seconds = 45))

        assertEquals("45 s", text)
    }

    @Test
    fun `a loaded metres set reads as weight and metres`() {
        val text = RestLogAction.format(
            context,
            MachineKind.WEIGHT_DISTANCE,
            SetDraft(weightKg = 10.0, reps = 0, distanceM = 200),
        )

        assertEquals("10 kg · 200 m", text)
    }

    private class LogTraining(private val log: MachineLog?) : StubTrainingRepository() {
        override fun observeMachineLog(machineId: Long): Flow<MachineLog?> = flowOf(log)
    }

    private fun set(weightKg: Double?, reps: Int?, type: SetType = SetType.NORMAL) = WorkoutSet(
        id = 1L, sessionId = 1L, machineId = 7L, position = 1,
        weightKg = weightKg, reps = reps, seconds = null, calories = null, distanceM = null,
        loggedAt = loggedAt, type = type,
    )

    private fun logOf(
        kind: MachineKind,
        lastTime: List<WorkoutSet> = emptyList(),
        thisSession: List<WorkoutSet>,
    ): MachineLog = MachineLog(
        machine = Machine(
            id = 7L,
            name = "Supino",
            muscleGroup = MuscleGroup.CHEST,
            kind = kind,
            stepKg = 2.5,
            setupNote = null,
            restSeconds = null,
            archived = false,
        ),
        lastTime = lastTime,
        lastTimeAt = null,
        thisSession = thisSession,
    )
}
