package com.boratreino.buildlogic.rules

/**
 * The module structure from CLAUDE.md, as code. Any build fails when it's broken.
 *
 * - :app wires everything together; nothing depends on it.
 * - :feature:* modules depend only on :core:* modules, never on each other.
 * - :core:* modules never depend on features, and only on the core modules listed here.
 * - Modules in [PURE_KOTLIN] must not use Android, so their logic stays plain and testable.
 * - [TESTING] holds shared test fakes: any module may use it from a test configuration (testImplementation, ...),
 *   none from main code (implementation, api, ...).
 * - [BASELINE_PROFILE] is the one module outside :core / :feature. It is a test-only module that drives the app on
 *   an emulator to generate the Baseline Profile; it is never shipped. Only :app may use it (the `baselineProfile`
 *   configuration of the androidx.baselineprofile plugin), and it may only point back at :app (its target project).
 */
object ModuleRules {
    const val APP = ":app"
    const val TESTING = ":core:testing"
    const val BASELINE_PROFILE = ":baselineprofile"
    private const val FEATURE_PREFIX = ":feature:"

    /** Every core module, with the core modules it may depend on. New ones must be added here on purpose. */
    val CORE_DEPENDENCIES: Map<String, Set<String>> = mapOf(
        // Models and rules in plain Kotlin: machines, routines, sessions, sets, progression, records, rotation, week goal.
        ":core:model" to emptySet(),
        // Room: tables, DAOs, migrations.
        ":core:database" to setOf(":core:model"),
        // Repositories over the database, backup export / import.
        ":core:data" to setOf(":core:model", ":core:database"),
        // This phone's choices (DataStore).
        ":core:settings" to setOf(":core:model"),
        // Rest timer notification, training-day reminders.
        ":core:notify" to setOf(":core:model", ":core:data", ":core:settings"),
        // Writing finished trainings to Health Connect (optional, write-only).
        ":core:health" to setOf(":core:model", ":core:data", ":core:settings"),
        // Automatic and full backups: database plus body settings.
        ":core:backup" to setOf(":core:model", ":core:data", ":core:settings"),
        // Theme, shared composables, strings used by more than one feature, icons.
        ":core:ui" to setOf(":core:model"),
        // Updating the app itself from the GitHub release page.
        ":core:update" to setOf(":core:model"),
        // Shared test fakes (stub repositories and settings, answering<T>(), TestClock); tests only.
        TESTING to setOf(":core:model", ":core:data", ":core:settings"),
        // Reading the bike console photo (on-device text recognition); the parsing rules stay in :core:model.
    )

    val PURE_KOTLIN: Set<String> = setOf(":core:model")

    /**
     * [dependsOn]: project dependencies of main code (implementation, api, ksp, ...).
     * [testDependsOn]: project dependencies of test configurations only (see [isTestConfiguration]).
     */
    data class Module(
        val path: String,
        val usesAndroid: Boolean,
        val dependsOn: Set<String>,
        val testDependsOn: Set<String> = emptySet(),
    )

    /**
     * Whether the Gradle configuration [name] only feeds tests: testImplementation, testDebugImplementation,
     * androidTestImplementation, kspTest, debugUnitTestRuntimeOnly, ... ("latest" style lower-case words don't count).
     */
    fun isTestConfiguration(name: String): Boolean =
        name.startsWith("test") || name.startsWith("androidTest") || "Test" in name

    fun violations(modules: List<Module>): List<String> = modules.flatMap { module ->
        listOfNotNull(placementViolation(module), androidViolation(module)) +
            module.dependsOn.filter { it != module.path }.mapNotNull { dependencyViolation(module.path, it) } +
            (module.testDependsOn - module.dependsOn).filter { it != module.path && it != TESTING }
                .mapNotNull { dependencyViolation(module.path, it) }
    }

    private fun isFeature(path: String) = path.startsWith(FEATURE_PREFIX) && path.count { it == ':' } == 2
    private fun isCore(path: String) = path in CORE_DEPENDENCIES

    private fun placementViolation(module: Module): String? = when {
        module.path == APP || module.path == BASELINE_PROFILE || isFeature(module.path) || isCore(module.path) -> null
        module.path.startsWith(":core:") ->
            "${module.path} is a new core module: add it to ModuleRules.CORE_DEPENDENCIES with what it may depend on"
        // Intermediate folders such as :core and :feature are fine as long as they hold no code.
        module.path == ":core" || module.path == ":feature" -> null
        else -> "${module.path} is outside the structure: modules go under :core:<name> or :feature:<name>"
    }

    private fun androidViolation(module: Module): String? =
        if (module.path in PURE_KOTLIN && module.usesAndroid) {
            "${module.path} must stay plain Kotlin: move Android code to another :core module or a feature"
        } else {
            null
        }

    private fun dependencyViolation(from: String, to: String): String? {
        val reason = when {
            to == BASELINE_PROFILE ->
                if (from == APP) null else "only $APP may use the baseline profile module"
            // The profile generator targets :app (targetProjectPath); that link may show up in its configurations.
            from == BASELINE_PROFILE ->
                if (to == APP) null else "$BASELINE_PROFILE may not depend on other modules (only its target, $APP)"
            to == APP -> "nothing may depend on $APP"
            to == TESTING ->
                "$TESTING holds test fakes: depend on it with testImplementation (a test configuration), never from main code"
            from == APP -> null
            isFeature(from) && isFeature(to) -> "features must not depend on each other; move what they share to a :core module"
            isFeature(from) && isCore(to) -> null
            isCore(from) && isFeature(to) -> "core modules must not depend on features"
            isCore(from) && isCore(to) ->
                if (to in CORE_DEPENDENCIES.getValue(from)) null
                else "$from may only depend on ${CORE_DEPENDENCIES.getValue(from).ifEmpty { setOf("nothing") }.joinToString()}"
            else -> null // Placement violations are reported separately.
        }
        return reason?.let { "$from -> $to: $it" }
    }
}
