package com.boratreino.core.notify

import android.Manifest
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.MachineKind
import com.boratreino.core.model.MachineLog
import com.boratreino.core.model.MuscleGroup
import com.boratreino.core.model.Machine
import com.boratreino.core.model.SetType
import com.boratreino.core.model.WorkoutSet
import com.boratreino.core.testing.StubTrainingRepository
import com.boratreino.core.testing.TestClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

/**
 * The rest timer remembers which machine's set started the rest, so the notifications can offer to log its next set.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RestTimerMachineTest {
    private val app = RuntimeEnvironment.getApplication()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val start: Instant = Instant.parse("2026-11-02T18:00:00Z")
    private lateinit var clock: TestClock
    private lateinit var scope: TestScope

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        createNotificationChannels(app)
        clock = TestClock(start, ZoneId.of("UTC"))
        scope = TestScope()
    }

    private fun timer(training: StubTrainingRepository? = null) =
        DefaultRestTimer(app, clock, scope, settings = null, training = training)

    @Test
    fun `a rest started for a machine keeps that machine in the state`() {
        val timer = timer()

        timer.start(90, machineId = 7L)

        assertEquals(7L, timer.state.value.machineId)
        assertTrue(timer.state.value.isRunning)
    }

    @Test
    fun `a rest started without a machine has no machine in the state`() {
        val timer = timer()

        timer.start(90)

        assertNull(timer.state.value.machineId)
    }

    @Test
    fun `skip clears the machine of the rest`() {
        val timer = timer()
        timer.start(90, machineId = 7L)

        timer.skip()

        assertNull(timer.state.value.machineId)
    }

    @Test
    fun `a new start replaces the machine of a running rest`() {
        val timer = timer()
        timer.start(90, machineId = 7L)

        timer.start(60, machineId = 9L)

        assertEquals(9L, timer.state.value.machineId)
    }

    @Test
    fun `a new start without a machine clears the machine of a running rest`() {
        val timer = timer()
        timer.start(90, machineId = 7L)

        timer.start(60)

        assertNull(timer.state.value.machineId)
    }

    @Test
    fun `extend keeps the machine of the rest`() {
        val timer = timer()
        timer.start(90, machineId = 7L)

        timer.extend(30)

        assertEquals(7L, timer.state.value.machineId)
    }

    @Test
    fun `the ongoing notification offers the log action for the next set of the machine`() {
        val timer = timer(LogTraining(logOf(machineId = 7L, weightKg = 40.0, reps = 8)))

        timer.start(90, machineId = 7L)
        scope.advanceUntilIdle()

        val actions = ongoingActionTitles()
        assertEquals(listOf("Log 40 kg × 8"), actions)
    }

    @Test
    fun `the ongoing notification has no log action without a machine`() {
        val timer = timer(LogTraining(logOf(machineId = 7L, weightKg = 40.0, reps = 8)))

        timer.start(90)
        scope.advanceUntilIdle()

        assertTrue(ongoingActionTitles().isEmpty())
    }

    @Test
    fun `the ongoing notification has no log action when the machine has no working set yet`() {
        val timer = timer(LogTraining(logOf(machineId = 7L, weightKg = 40.0, reps = 8, thisSession = emptyList())))

        timer.start(90, machineId = 7L)
        scope.advanceUntilIdle()

        assertTrue(ongoingActionTitles().isEmpty())
    }

    private fun ongoingActionTitles(): List<String> {
        scope.runCurrent()
        val notification = shadowOf(manager).allNotifications.last()
        return notification.actions.orEmpty().map { it.title.toString() }
    }

    private class LogTraining(private val log: MachineLog?) : StubTrainingRepository() {
        override fun observeMachineLog(machineId: Long): Flow<MachineLog?> = flowOf(log)
    }

    private fun logOf(
        machineId: Long,
        weightKg: Double,
        reps: Int,
        thisSession: List<WorkoutSet>? = null,
    ): MachineLog {
        val machine = Machine(
            id = machineId,
            name = "Supino",
            muscleGroup = MuscleGroup.CHEST,
            kind = MachineKind.WEIGHT_REPS,
            stepKg = 2.5,
            setupNote = null,
            restSeconds = null,
            archived = false,
        )
        val session = thisSession ?: listOf(
            WorkoutSet(
                id = 1L, sessionId = 1L, machineId = machineId, position = 1,
                weightKg = weightKg, reps = reps, seconds = null, calories = null, distanceM = null,
                loggedAt = start, type = SetType.NORMAL,
            ),
        )
        return MachineLog(machine = machine, lastTime = emptyList(), lastTimeAt = null, thisSession = session)
    }
}
