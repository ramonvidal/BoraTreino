package com.boratreino.buildlogic.rules

import com.boratreino.buildlogic.rules.ModuleRules.Module
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BaselineProfileRuleTest {
    private val baseline = ModuleRules.BASELINE_PROFILE

    private val onlyAppMessage = "%s -> $baseline: only :app may use the baseline profile module"

    /** A small structure that follows the contract. */
    private val structure: List<Module> = listOf(
        Module(":core:model", usesAndroid = false, dependsOn = emptySet()),
        Module(":core:ui", usesAndroid = true, dependsOn = setOf(":core:model")),
        Module(":feature:today", usesAndroid = true, dependsOn = setOf(":core:model", ":core:ui")),
        Module(":app", usesAndroid = true, dependsOn = setOf(":core:model", ":core:ui", ":feature:today")),
    )

    private fun withModule(replacement: Module): List<Module> =
        structure.map { if (it.path == replacement.path) replacement else it }

    private fun withExtra(extra: Module): List<Module> = structure + extra

    private fun baselineModule(dependsOn: Set<String> = emptySet()) =
        Module(baseline, usesAndroid = true, dependsOn = dependsOn)

    @Test
    fun `the baseline profile module has no placement violation`() {
        assertEquals(emptyList<String>(), ModuleRules.violations(withExtra(baselineModule())))
        assertEquals(emptyList<String>(), ModuleRules.violations(withExtra(baselineModule(setOf(":app")))))
    }

    @Test
    fun `app may depend on the baseline profile module`() {
        val app = structure.single { it.path == ":app" }
        val violations = ModuleRules.violations(
            withExtra(baselineModule(setOf(":app"))).map {
                if (it.path == ":app") app.copy(dependsOn = app.dependsOn + baseline) else it
            },
        )
        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun `the baseline profile module may depend on app`() {
        assertEquals(
            emptyList<String>(),
            ModuleRules.violations(withExtra(baselineModule(setOf(":app")))),
        )
    }

    @Test
    fun `the baseline profile module may not depend on other project modules`() {
        for (dependency in listOf(":core:model", ":core:ui", ":feature:today")) {
            val violations = ModuleRules.violations(withExtra(baselineModule(setOf(dependency))))
            assertTrue("$baseline -> $dependency should fail", violations.isNotEmpty())
        }
    }

    @Test
    fun `a feature depending on the baseline profile module fails with the rule message`() {
        val violations = ModuleRules.violations(
            withModule(Module(":feature:today", usesAndroid = true, dependsOn = setOf(":core:model", ":core:ui", baseline))),
        )
        assertTrue(violations.contains(onlyAppMessage.format(":feature:today")))
    }

    @Test
    fun `a core module depending on the baseline profile module fails with the rule message`() {
        val violations = ModuleRules.violations(
            withModule(Module(":core:model", usesAndroid = false, dependsOn = setOf(baseline))),
        )
        assertTrue(violations.contains(onlyAppMessage.format(":core:model")))
    }

    @Test
    fun `another made-up module depending on the baseline profile module fails with the rule message`() {
        val violations = ModuleRules.violations(
            withExtra(Module(":tools", usesAndroid = false, dependsOn = setOf(baseline))),
        )
        assertTrue(violations.contains(onlyAppMessage.format(":tools")))
    }

    @Test
    fun `a test configuration depending on the baseline profile module fails with the rule message`() {
        val feature = structure.single { it.path == ":feature:today" }
        val violations = ModuleRules.violations(
            withModule(feature.copy(testDependsOn = setOf(baseline))),
        )
        assertTrue(violations.contains(onlyAppMessage.format(":feature:today")))
    }

    @Test
    fun `nothing except app and the baseline profile module may depend on app`() {
        for (path in listOf(":feature:today", ":core:ui", ":core:model")) {
            val module = structure.single { it.path == path }
            val violations = ModuleRules.violations(
                withModule(module.copy(dependsOn = module.dependsOn + ":app")),
            )
            assertTrue("$path -> :app should fail", violations.isNotEmpty())
        }
        val violations = ModuleRules.violations(withExtra(baselineModule(setOf(":app"))))
        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun `another unknown top level module is still a placement violation`() {
        val violations = ModuleRules.violations(
            withExtra(baselineModule(setOf(":app"))) + Module(":tools", usesAndroid = false, dependsOn = emptySet()),
        )
        assertTrue(violations.any { it.startsWith(":tools is outside the structure") })
        assertTrue(violations.none { it.startsWith("$baseline is ") })
    }
}
