package com.boratreino.core.database

import com.boratreino.core.model.BackupData
import com.boratreino.core.model.BodyMeasurement
import com.boratreino.core.model.Machine
import com.boratreino.core.model.PlannedWorkout
import com.boratreino.core.model.Routine
import com.boratreino.core.model.RoutineItem
import com.boratreino.core.model.RoutinePlan
import com.boratreino.core.model.ScheduleMode
import com.boratreino.core.model.Session
import com.boratreino.core.model.SessionSummary
import com.boratreino.core.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/** Machines, sessions and sets, in model types only. Room stays behind this interface. */
interface WorkoutStore {
    // Machines

    /** By name, case-insensitive. Archived ones only when [includeArchived]. */
    fun observeMachines(includeArchived: Boolean): Flow<List<Machine>>
    fun observeMachine(id: Long): Flow<Machine?>
    /** Not archived, most recently logged first; machines without sets are left out. */
    fun observeRecentMachines(limit: Int): Flow<List<Machine>>
    /** Id 0 inserts, else updates. Returns the id. */
    suspend fun saveMachine(machine: Machine): Long
    /**
     * Inserts [machine] (id ignored) unless one with the same name (case-insensitive) exists; in
     * that case that one is unarchived. Returns the id either way. One transaction.
     */
    suspend fun addMachineOrUnarchive(machine: Machine): Long
    suspend fun setMachineArchived(id: Long, archived: Boolean)

    // Sessions and sets

    /** The open session (no end time), or null. */
    fun observeOpenSession(): Flow<Session?>
    suspend fun openSession(): Session?
    /** All sets of a session, grouped by machine, in position order. */
    fun observeSessionSets(sessionId: Long): Flow<List<WorkoutSet>>
    /** One machine's sets in one session, in position order. */
    fun observeMachineSets(sessionId: Long, machineId: Long): Flow<List<WorkoutSet>>
    /** The machine's sets in its most recent session other than [excludeSessionId] (use -1 for none). */
    fun observeLastTimeSets(machineId: Long, excludeSessionId: Long): Flow<List<WorkoutSet>>

    /** Time of the session's latest set, or null when it has none. */
    suspend fun lastSetAt(sessionId: Long): Instant?
    /** Sets of [machineId] already in the session. */
    suspend fun setCount(sessionId: Long, machineId: Long): Int
    /** Machine and set counts of a session. */
    suspend fun summary(sessionId: Long): SessionSummary

    /** Inserts a new session (id ignored) and returns its id. */
    suspend fun insertSession(session: Session): Long
    suspend fun setSessionEnd(sessionId: Long, endedAt: Instant?)
    /** True when an open session other than [sessionId] exists. */
    suspend fun hasOtherOpenSession(sessionId: Long): Boolean

    /** Inserts the set. A set with id 0 gets a new id; otherwise it keeps its id (undo of delete). Returns the id. */
    suspend fun insertSet(set: WorkoutSet): Long
    suspend fun updateSet(set: WorkoutSet)
    suspend fun deleteSet(setId: Long)

    /** Sets the session's routine (null = none). */
    suspend fun setSessionRoutine(sessionId: Long, routineId: Long?)

    /** Flags the session as an extra workout (does not advance the rotation) or not. */
    suspend fun setSessionExtra(sessionId: Long, extra: Boolean)

    /** Routine of the most recent finished session that had one, or null. */
    fun observeLastRoutineId(): Flow<Long?>
    suspend fun lastRoutineId(): Long?

    // History

    /**
     * The machine's sets in its last [limit] sessions other than [excludeSessionId] (-1 for none),
     * one list per session, most recent session first, each in position order. Sessions without
     * sets of this machine are left out.
     */
    fun observeLastSessionSets(machineId: Long, excludeSessionId: Long, limit: Int): Flow<List<List<WorkoutSet>>>
    /** Every set ever logged on the machine, any session. */
    suspend fun machineSets(machineId: Long): List<WorkoutSet>
    /** Sets on any of [machineIds] logged strictly before [before]. */
    suspend fun machinesSetsBefore(machineIds: List<Long>, before: Instant): List<WorkoutSet>
    /** All sets of a session in logged order. */
    suspend fun sessionSets(sessionId: Long): List<WorkoutSet>

    // Routines

    /** The single plan, or null before first use. */
    fun observePlan(): Flow<RoutinePlan?>
    suspend fun plan(): RoutinePlan?
    /** Returns the plan, creating it (IN_TURN) when there is none. */
    suspend fun ensurePlan(): RoutinePlan
    suspend fun setScheduleMode(planId: Long, mode: ScheduleMode)
    /** The weekdays the owner trains; empty = every day. */
    suspend fun setTrainingDays(planId: Long, days: Set<DayOfWeek>)
    /** The plan's routines by position. */
    fun observeRoutines(planId: Long): Flow<List<Routine>>
    suspend fun routines(planId: Long): List<Routine>
    fun observeRoutine(id: Long): Flow<Routine?>
    /** Items of every routine, by routine then position. */
    fun observeAllRoutineItems(): Flow<List<RoutineItem>>
    /** One routine's items by position. */
    fun observeRoutineItems(routineId: Long): Flow<List<RoutineItem>>
    /** Inserts a new routine (id ignored) and returns its id. */
    suspend fun insertRoutine(routine: Routine): Long
    suspend fun updateRoutine(routine: Routine)
    suspend fun setRoutinePosition(id: Long, position: Int)
    /** Deletes the routine and its items; sessions keep their sets and lose the routine link. */
    suspend fun deleteRoutine(id: Long)
    /** Replaces the routine's items with [items] (stored as given). */
    suspend fun replaceRoutineItems(routineId: Long, items: List<RoutineItem>)

    // Calendar and history

    /** Sessions with startedAt in [start, end), by startedAt. */
    fun observeSessionsStartedBetween(start: Instant, end: Instant): Flow<List<Session>>
    /** Sets of the sessions with startedAt in [start, end). */
    fun observeSetsOfSessionsStartedBetween(start: Instant, end: Instant): Flow<List<WorkoutSet>>
    /** The start time of every session. */
    fun observeSessionStarts(): Flow<List<Instant>>
    fun observeSession(id: Long): Flow<Session?>
    suspend fun session(id: Long): Session?
    /** Routines of every plan by position. */
    fun observeAllRoutines(): Flow<List<Routine>>
    suspend fun allRoutines(): List<Routine>
    /** The machine's sets in its most recent session that started before session [sessionId]'s. */
    suspend fun lastTimeBefore(sessionId: Long, machineId: Long): List<WorkoutSet>
    /** Deletes the session; its sets go with it (cascade). */
    suspend fun deleteSession(sessionId: Long)
    /** Re-inserts [session] and [sets] with their ids, in one transaction. */
    suspend fun restoreSession(session: Session, sets: List<WorkoutSet>)
    /** Every machine, archived included. */
    suspend fun machines(): List<Machine>

    // Deleting machines and editing fichas

    /** How many sets were ever logged on the machine. */
    suspend fun machineSetCount(machineId: Long): Int
    /** Names of the routines that contain the machine, by routine position. */
    suspend fun routineNamesWithMachine(machineId: Long): List<String>
    /**
     * Removes the machine from every routine and deletes it, in one transaction. Returns false,
     * changing nothing, when it has logged sets or doesn't exist.
     */
    suspend fun deleteMachine(machineId: Long): Boolean
    /** One routine's items by position. */
    suspend fun routineItems(routineId: Long): List<RoutineItem>

    // Progress

    /** Every set ever logged, by logged time. */
    fun observeAllSets(): Flow<List<WorkoutSet>>
    /** Every session, open or closed, by start time. */
    fun observeSessions(): Flow<List<Session>>
    /**
     * The latest session of [routineId] (by start, ties by lowest id) other than [excludeSessionId] that started
     * before [before], and finished (has an end) when [finishedOnly]; null when none. One indexed query, not a history scan.
     */
    suspend fun previousSessionOfRoutine(routineId: Long, before: Instant, excludeSessionId: Long, finishedOnly: Boolean): Session?

    // Planned workouts

    /** Workouts planned ahead, ordered by date, then position, then routine id. */
    fun observePlannedWorkouts(): Flow<List<PlannedWorkout>>
    /** Plans [routineId] on [date] at the end of that day's order (max position + 1, 0 for the first); ignored if already planned. The routine must exist. */
    suspend fun setPlannedWorkout(date: LocalDate, routineId: Long)
    /** Gives the ids in [routineIds] that are planned on [date] positions 0..n-1 in that order, in one transaction; other plans are untouched, unknown ids ignored. */
    suspend fun reorderPlannedWorkouts(date: LocalDate, routineIds: List<Long>)
    /** Removes [routineId]'s plan on [date]; other routines planned that day stay. */
    suspend fun clearPlannedWorkout(date: LocalDate, routineId: Long)

    // Body measurements

    /** Every measurement, newest date first, then highest id first. */
    fun observeMeasurements(): Flow<List<BodyMeasurement>>
    /** Inserts [measurement] (id ignored) and returns its new id. */
    suspend fun addMeasurement(measurement: BodyMeasurement): Long
    /** One measurement, or null when missing. */
    suspend fun measurement(id: Long): BodyMeasurement?
    /** Deletes the measurement; nothing happens when it is missing. */
    suspend fun deleteMeasurement(id: Long)
    /** Re-inserts [measurement] with its own id (replacing one with that id). */
    suspend fun restoreMeasurement(measurement: BodyMeasurement)

    // Backup

    /** Everything stored, read in one transaction. */
    suspend fun exportAll(): BackupData
    /**
     * Replaces everything stored with [data], ids kept, in one transaction (deletes in foreign-key
     * order, inserts parents first). New rows get ids after the highest one ever used.
     */
    suspend fun replaceAll(data: BackupData)

    /** Runs [block] as one database transaction. */
    suspend fun <T> inTransaction(block: suspend () -> T): T
}
