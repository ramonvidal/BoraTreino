package com.boratreino.buildlogic

import com.android.build.api.dsl.TestExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * The `:baselineprofile` module: an Android test module with the Baseline Profile producer plugin. It drives the
 * real app on a connected device and writes the profile that `:app` ships (see baseline-profile.yml). Test-only,
 * never shipped. The module's own build file sets the target app and the producer options.
 */
class AndroidBaselineProfileConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.test")
        pluginManager.apply("org.jetbrains.kotlin.android")
        // After com.android.test: the plugin acts as the producer because it finds a test module.
        pluginManager.apply("androidx.baselineprofile")
        extensions.configure<TestExtension> {
            configureKotlinAndroid(this)
            defaultConfig.targetSdk = TARGET_SDK
            defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            // The test runs in its own process, so it can start, kill and recompile the app under test.
            experimentalProperties["android.experimental.self-instrumenting"] = true
        }
    }
}
