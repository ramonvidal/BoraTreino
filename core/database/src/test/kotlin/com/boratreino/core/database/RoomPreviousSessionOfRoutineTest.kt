package com.boratreino.core.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.boratreino.core.model.Routine
import com.boratreino.core.model.Session
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

/** [WorkoutStore.previousSessionOfRoutine] against a real in-memory database: which session it picks. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RoomPreviousSessionOfRoutineTest {
    private val before: Instant = Instant.parse("2026-12-10T18:00:00Z")
    private lateinit var db: BoraTreinoDatabase
    private lateinit var store: WorkoutStore

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), BoraTreinoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = RoomWorkoutStore(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun daysBefore(days: Long): Instant = before.minus(Duration.ofDays(days))

    private suspend fun routine(shortName: String): Long {
        val planId = store.ensurePlan().id
        return store.insertRoutine(Routine(0, planId, "Routine $shortName", shortName, 0, emptySet()))
    }

    /** A session that started at [startedAt]; [finished] gives it an end one hour later. */
    private suspend fun session(routineId: Long, startedAt: Instant, finished: Boolean = true): Long =
        store.insertSession(
            Session(
                id = 0,
                startedAt = startedAt,
                endedAt = if (finished) startedAt.plus(Duration.ofHours(1)) else null,
                routineId = routineId,
                note = null,
            ),
        )

    private suspend fun previous(routineId: Long, excludeSessionId: Long = NO_SESSION, finishedOnly: Boolean = false): Long? =
        store.previousSessionOfRoutine(routineId, before, excludeSessionId, finishedOnly)?.id

    @Test
    fun `sessions of other routines are ignored`() = runTest {
        val routineA = routine("A")
        val routineB = routine("B")
        val ofA = session(routineA, daysBefore(3))
        session(routineB, daysBefore(1))

        assertEquals(ofA, previous(routineA))
    }

    @Test
    fun `the excluded session is ignored`() = runTest {
        val routineA = routine("A")
        val earlier = session(routineA, daysBefore(3))
        val latest = session(routineA, daysBefore(1))

        assertEquals(earlier, previous(routineA, excludeSessionId = latest))
    }

    @Test
    fun `a session starting exactly at before is ignored`() = runTest {
        val routineA = routine("A")
        val earlier = session(routineA, daysBefore(1))
        session(routineA, before)

        assertEquals(earlier, previous(routineA))
    }

    @Test
    fun `unfinished sessions are skipped only when finishedOnly`() = runTest {
        val routineA = routine("A")
        val finished = session(routineA, daysBefore(3))
        val open = session(routineA, daysBefore(1), finished = false)

        assertEquals(finished, previous(routineA, finishedOnly = true))
        assertEquals(open, previous(routineA, finishedOnly = false))
    }

    @Test
    fun `the latest start wins`() = runTest {
        val routineA = routine("A")
        session(routineA, daysBefore(5))
        val latest = session(routineA, daysBefore(2))
        session(routineA, daysBefore(4))

        assertEquals(latest, previous(routineA))
    }

    @Test
    fun `on equal starts the lowest id wins`() = runTest {
        val routineA = routine("A")
        val first = session(routineA, daysBefore(2))
        session(routineA, daysBefore(2))

        assertEquals(first, previous(routineA))
    }

    @Test
    fun `no earlier session gives null`() = runTest {
        val routineA = routine("A")
        session(routineA, before)

        assertNull(previous(routineA))
    }

    private companion object {
        const val NO_SESSION = -1L
    }
}
