package com.boratreino.core.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The whole training history, as stored in a backup file. */
data class BackupData(
    val machines: List<Machine>,
    val plans: List<RoutinePlan>,
    val routines: List<Routine>,
    val items: List<RoutineItem>,
    val sessions: List<Session>,
    val sets: List<WorkoutSet>,
    val plannedWorkouts: List<PlannedWorkout> = emptyList(),
    /** Body measurements; empty for backups made before version 7. */
    val measurements: List<BodyMeasurement> = emptyList(),
    /** The owner's body profile; null for backups made before version 13 (or when none was set). */
    val body: BodyProfile? = null,
    /** Weigh-ins; empty for backups made before version 13. */
    val weights: List<WeightEntry> = emptyList(),
)

/** Counts and date range of a backup; days come from each session's startedAt in the given zone. */
data class BackupSummary(
    val machines: Int,
    val routines: Int,
    val sessions: Int,
    val sets: Int,
    val firstDay: LocalDate?,
    val lastDay: LocalDate?,
)

/**
 * The same data without the sessions that have no sets (a session exists only while it has sets). Ids and every
 * other table are kept as they are. Applied when importing, so older backups with empty sessions still import.
 */
fun BackupData.withoutEmptySessions(): BackupData {
    val withSets = sets.mapTo(HashSet()) { it.sessionId }
    return if (sessions.all { it.id in withSets }) this else copy(sessions = sessions.filter { it.id in withSets })
}

fun BackupData.summary(zone: ZoneId): BackupSummary {
    val days = sessions.map { it.startedAt.atZone(zone).toLocalDate() }
    return BackupSummary(
        machines = machines.size,
        routines = routines.size,
        sessions = sessions.size,
        sets = sets.size,
        firstDay = days.minOrNull(),
        lastDay = days.maxOrNull(),
    )
}

sealed interface BackupDecodeResult {
    data class Ok(val data: BackupData, val exportedAt: Instant?) : BackupDecodeResult

    /** Not JSON, wrong "app", missing or odd fields, broken references. */
    data class Invalid(val reason: String) : BackupDecodeResult

    data class TooNew(val version: Int) : BackupDecodeResult
}

object BackupCodec {
    /** 13: body profile and weigh-ins. 12: kinds WEIGHT_TIME, WEIGHT_DISTANCE, TIME. */
    const val FORMAT_VERSION = 13
    private const val APP = "boratreino"

    fun encode(data: BackupData, exportedAt: Instant): String {
        val root = linkedMapOf<String, Any?>(
            "app" to APP,
            "version" to FORMAT_VERSION,
            "exportedAt" to exportedAt.toString(),
            "machines" to data.machines.map {
                linkedMapOf(
                    "id" to it.id,
                    "name" to it.name,
                    "muscleGroup" to it.muscleGroup.name,
                    "kind" to it.kind.name,
                    "stepKg" to it.stepKg,
                    "setupNote" to it.setupNote,
                    "restSeconds" to it.restSeconds,
                    "archived" to it.archived,
                    "libraryId" to it.libraryId,
                )
            },
            "plans" to data.plans.map {
                linkedMapOf(
                    "id" to it.id,
                    "scheduleMode" to it.scheduleMode.name,
                    "trainingDays" to it.trainingDays.sortedBy { d -> d.value }.map { d -> d.name },
                )
            },
            "routines" to data.routines.map {
                linkedMapOf(
                    "id" to it.id,
                    "planId" to it.planId,
                    "name" to it.name,
                    "shortName" to it.shortName,
                    "position" to it.position,
                    "weekdays" to it.weekdays.sortedBy { d -> d.value }.map { d -> d.name },
                )
            },
            "items" to data.items.map {
                linkedMapOf(
                    "routineId" to it.routineId,
                    "machineId" to it.machineId,
                    "position" to it.position,
                    "targetSets" to it.targetSets,
                    "repsMin" to it.repsMin,
                    "repsMax" to it.repsMax,
                )
            },
            "sessions" to data.sessions.map {
                linkedMapOf(
                    "id" to it.id,
                    "startedAt" to it.startedAt.toString(),
                    "endedAt" to it.endedAt?.toString(),
                    "routineId" to it.routineId,
                    "note" to it.note,
                    "isExtra" to it.isExtra,
                )
            },
            "sets" to data.sets.map {
                linkedMapOf(
                    "id" to it.id,
                    "sessionId" to it.sessionId,
                    "machineId" to it.machineId,
                    "position" to it.position,
                    "weightKg" to it.weightKg,
                    "reps" to it.reps,
                    "seconds" to it.seconds,
                    "calories" to it.calories,
                    "distanceM" to it.distanceM,
                    "loggedAt" to it.loggedAt.toString(),
                    "type" to it.type.name,
                    "intensity" to it.intensity,
                )
            },
            "plannedWorkouts" to data.plannedWorkouts.sortedWith(compareBy({ it.date }, { it.position }, { it.routineId })).map {
                linkedMapOf(
                    "date" to it.date.toString(),
                    "routineId" to it.routineId,
                    "position" to it.position,
                )
            },
            "measurements" to data.measurements.sortedWith(compareBy({ it.date }, { it.type }, { it.id })).map {
                linkedMapOf(
                    "id" to it.id,
                    "date" to it.date.toString(),
                    "type" to it.type.name,
                    "valueCm" to it.valueCm,
                )
            },
            "body" to data.body?.let {
                linkedMapOf(
                    "sex" to it.sex.name,
                    "birthYear" to it.birthYear,
                    "heightCm" to it.heightCm,
                    "weightKg" to it.weightKg,
                    "goalAdjustmentPercent" to it.goalAdjustmentPercent,
                    "manualBmrKcal" to it.manualBmrKcal,
                )
            },
            "weights" to data.weights.sortedBy { it.date }.map {
                linkedMapOf(
                    "date" to it.date.toString(),
                    "kg" to it.kg,
                )
            },
        )
        return Json.write(root)
    }

    /** Never throws. */
    fun decode(text: String): BackupDecodeResult =
        try {
            decodeOrThrow(text)
        } catch (e: BackupProblem) {
            BackupDecodeResult.Invalid(e.message ?: "Invalid backup")
        } catch (e: JsonException) {
            BackupDecodeResult.Invalid("Not valid JSON: ${e.message}")
        } catch (e: IllegalArgumentException) {
            BackupDecodeResult.Invalid(e.message ?: "Invalid value")
        } catch (e: Exception) {
            BackupDecodeResult.Invalid("Unreadable backup")
        } catch (e: StackOverflowError) {
            BackupDecodeResult.Invalid("Unreadable backup")
        }

    private class BackupProblem(message: String) : Exception(message)

    private fun problem(message: String): Nothing = throw BackupProblem(message)

    private fun decodeOrThrow(text: String): BackupDecodeResult {
        val root = Json.parse(text) as? Map<*, *> ?: problem("The file is not a JSON object")
        if (root["app"] != APP) problem("Not a $APP backup")
        val version = intOf(root, "version")
        if (version < 1) problem("Bad version $version")
        if (version > FORMAT_VERSION) return BackupDecodeResult.TooNew(version)

        val exportedAt = when (val raw = root["exportedAt"]) {
            null -> null
            is String -> instantOf(raw, "exportedAt")
            else -> problem("exportedAt must be text")
        }

        val machines = objects(root, "machines").map {
            Machine(
                id = longOf(it, "id"),
                name = stringOf(it, "name"),
                muscleGroup = enumOf<MuscleGroup>(it, "muscleGroup"),
                kind = enumOf<MachineKind>(it, "kind"),
                stepKg = doubleOf(it, "stepKg"),
                setupNote = optString(it, "setupNote"),
                restSeconds = optInt(it, "restSeconds"),
                archived = boolOf(it, "archived"),
                libraryId = optString(it, "libraryId"),
            )
        }
        val plans = objects(root, "plans").map {
            val trainingDays = when (val raw = it["trainingDays"]) {
                null -> emptySet()
                is List<*> -> raw.map { d ->
                    val name = d as? String ?: problem("trainingDays must be weekday names")
                    try {
                        DayOfWeek.valueOf(name)
                    } catch (e: IllegalArgumentException) {
                        problem("Unknown weekday $name")
                    }
                }.toSet()
                else -> problem("trainingDays must be a list")
            }
            RoutinePlan(longOf(it, "id"), enumOf<ScheduleMode>(it, "scheduleMode"), trainingDays)
        }
        val routines = objects(root, "routines").map {
            val days = (it["weekdays"] as? List<*> ?: problem("weekdays must be a list")).map { d ->
                val name = d as? String ?: problem("weekday must be text")
                try {
                    DayOfWeek.valueOf(name)
                } catch (e: IllegalArgumentException) {
                    problem("Unknown weekday $name")
                }
            }.toSet()
            Routine(
                id = longOf(it, "id"),
                planId = longOf(it, "planId"),
                name = stringOf(it, "name"),
                shortName = stringOf(it, "shortName"),
                position = intOf(it, "position"),
                weekdays = days,
            )
        }
        val items = objects(root, "items").map {
            RoutineItem(
                routineId = longOf(it, "routineId"),
                machineId = longOf(it, "machineId"),
                position = intOf(it, "position"),
                targetSets = intOf(it, "targetSets"),
                repsMin = intOf(it, "repsMin"),
                repsMax = intOf(it, "repsMax"),
            )
        }
        val sessions = objects(root, "sessions").map {
            Session(
                id = longOf(it, "id"),
                startedAt = instantOf(stringOf(it, "startedAt"), "startedAt"),
                endedAt = optString(it, "endedAt")?.let { s -> instantOf(s, "endedAt") },
                routineId = optLong(it, "routineId"),
                note = optString(it, "note"),
                isExtra = if (it["isExtra"] == null) false else boolOf(it, "isExtra"),
            )
        }
        val sets = objects(root, "sets").map {
            WorkoutSet(
                id = longOf(it, "id"),
                sessionId = longOf(it, "sessionId"),
                machineId = longOf(it, "machineId"),
                position = intOf(it, "position"),
                weightKg = optDouble(it, "weightKg"),
                reps = optInt(it, "reps"),
                seconds = optInt(it, "seconds"),
                calories = optInt(it, "calories"),
                distanceM = optInt(it, "distanceM"),
                loggedAt = instantOf(stringOf(it, "loggedAt"), "loggedAt"),
                type = optString(it, "type")
                    ?.let { name -> SetType.entries.firstOrNull { t -> t.name == name } }
                    ?: SetType.NORMAL,
                // Whole numbers (version 10 and older) and decimals (11+) both read; rounded half-up to 2 decimals,
                // out of range -> Invalid. Version 10's watts, heartRate, wattsPerKg, tss and intensityFactor are ignored.
                intensity = optDouble(it, "intensity")?.let { v ->
                    java.math.BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()
                },
            )
        }

        val plannedWorkouts = when (val raw = root["plannedWorkouts"]) {
            null -> emptyList()
            is List<*> -> raw.map {
                val o = it as? Map<*, *> ?: problem("\"plannedWorkouts\" must hold objects")
                PlannedWorkout(dateOf(stringOf(o, "date"), "date"), longOf(o, "routineId"), optInt(o, "position") ?: 0)
            }
            else -> problem("\"plannedWorkouts\" must be a list")
        }

        val measurements = when (val raw = root["measurements"]) {
            null -> emptyList()
            is List<*> -> raw.map {
                val o = it as? Map<*, *> ?: problem("\"measurements\" must hold objects")
                BodyMeasurement(
                    id = longOf(o, "id"),
                    date = dateOf(stringOf(o, "date"), "date"),
                    type = enumOf<MeasurementType>(o, "type"),
                    valueCm = doubleOf(o, "valueCm"),
                )
            }
            else -> problem("\"measurements\" must be a list")
        }

        val body = when (val raw = root["body"]) {
            null -> null
            is Map<*, *> -> BodyProfile(
                sex = enumOf<Sex>(raw, "sex"),
                birthYear = intOf(raw, "birthYear"),
                heightCm = intOf(raw, "heightCm"),
                weightKg = doubleOf(raw, "weightKg"),
                goalAdjustmentPercent = optInt(raw, "goalAdjustmentPercent") ?: 0,
                manualBmrKcal = optInt(raw, "manualBmrKcal"),
            )
            else -> problem("\"body\" must be an object")
        }

        val weights = when (val raw = root["weights"]) {
            null -> emptyList()
            is List<*> -> raw.map {
                val o = it as? Map<*, *> ?: problem("\"weights\" must hold objects")
                WeightEntry(dateOf(stringOf(o, "date"), "date"), doubleOf(o, "kg"))
            }
            else -> problem("\"weights\" must be a list")
        }

        val machineIds = machines.map { it.id }.toSet()
        val planIds = plans.map { it.id }.toSet()
        val routineIds = routines.map { it.id }.toSet()
        val sessionIds = sessions.map { it.id }.toSet()
        if (routines.any { it.planId !in planIds }) problem("A routine points to a missing plan")
        if (items.any { it.routineId !in routineIds }) problem("A routine item points to a missing routine")
        if (items.any { it.machineId !in machineIds }) problem("A routine item points to a missing machine")
        if (sessions.any { it.routineId != null && it.routineId !in routineIds }) {
            problem("A session points to a missing routine")
        }
        if (plannedWorkouts.any { it.routineId !in routineIds }) {
            problem("A planned workout points to a missing routine")
        }
        if (plannedWorkouts.map { it.date to it.routineId }.toSet().size != plannedWorkouts.size) {
            problem("The same routine is planned twice on the same day")
        }
        if (sets.any { it.sessionId !in sessionIds }) problem("A set points to a missing session")
        if (sets.any { it.machineId !in machineIds }) problem("A set points to a missing machine")

        return BackupDecodeResult.Ok(BackupData(machines, plans, routines, items, sessions, sets, plannedWorkouts, measurements, body, weights), exportedAt)
    }

    private fun objects(root: Map<*, *>, key: String): List<Map<*, *>> {
        val list = root[key] as? List<*> ?: problem("Missing list \"$key\"")
        return list.map { it as? Map<*, *> ?: problem("\"$key\" must hold objects") }
    }

    private fun text(map: Map<*, *>, key: String): String? = (map[key] as? Json.JsonNumber)?.text

    private fun longOf(map: Map<*, *>, key: String): Long =
        text(map, key)?.toLongOrNull() ?: problem("\"$key\" must be a whole number")

    private fun intOf(map: Map<*, *>, key: String): Int =
        text(map, key)?.toIntOrNull() ?: problem("\"$key\" must be a whole number")

    private fun doubleOf(map: Map<*, *>, key: String): Double =
        text(map, key)?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: problem("\"$key\" must be a number")

    private fun optLong(map: Map<*, *>, key: String): Long? =
        if (map[key] == null) null else longOf(map, key)

    private fun optInt(map: Map<*, *>, key: String): Int? =
        if (map[key] == null) null else intOf(map, key)

    private fun optDouble(map: Map<*, *>, key: String): Double? =
        if (map[key] == null) null else doubleOf(map, key)

    private fun stringOf(map: Map<*, *>, key: String): String =
        map[key] as? String ?: problem("\"$key\" must be text")

    private fun optString(map: Map<*, *>, key: String): String? =
        if (map[key] == null) null else stringOf(map, key)

    private fun boolOf(map: Map<*, *>, key: String): Boolean =
        map[key] as? Boolean ?: problem("\"$key\" must be true or false")

    private inline fun <reified E : Enum<E>> enumOf(map: Map<*, *>, key: String): E {
        val name = stringOf(map, key)
        return enumValues<E>().firstOrNull { it.name == name } ?: problem("Unknown value \"$name\" for \"$key\"")
    }

    private fun dateOf(value: String, key: String): LocalDate =
        try {
            LocalDate.parse(value)
        } catch (e: Exception) {
            problem("\"$key\" is not a valid date")
        }

    private fun instantOf(value: String, key: String): Instant =
        try {
            Instant.parse(value)
        } catch (e: Exception) {
            problem("\"$key\" is not a valid time")
        }
}

/** Names and pruning of the automatic backups kept next to the manual ones. */
object AutoBackupRules {
    /** How many automatic backups are kept. */
    const val KEEP = 4

    private const val PREFIX = "boratreino-auto-"
    private const val SUFFIX = ".json"

    fun fileName(date: LocalDate): String = "$PREFIX$date$SUFFIX"

    /** True for a name made by [fileName]: the prefix, a valid ISO date and the suffix. */
    fun isAutoFile(name: String): Boolean = dateOf(name) != null

    /** The automatic files beyond the [KEEP] newest (by the date in the name); other files are never listed. */
    fun toDelete(names: List<String>): List<String> =
        names.mapNotNull { n -> dateOf(n)?.let { n to it } }
            .sortedWith(compareByDescending<Pair<String, LocalDate>> { it.second }.thenByDescending { it.first })
            .drop(KEEP)
            .map { it.first }

    private fun dateOf(name: String): LocalDate? {
        if (!name.startsWith(PREFIX) || !name.endsWith(SUFFIX)) return null
        return try {
            LocalDate.parse(name.substring(PREFIX.length, name.length - SUFFIX.length))
        } catch (e: Exception) {
            null
        }
    }
}
