// Generates the app's Baseline Profile on a connected emulator (.github/workflows/baseline-profile.yml).
// Test-only: nothing ships from here, and only :app uses it (its `baselineProfile` configuration).
plugins {
    id("boratreino.android.baselineprofile")
}

android {
    namespace = "com.boratreino.baselineprofile"
    targetProjectPath = ":app"
    // The profile is generated against the GitHub APK (application id com.boratreino). This module has no
    // flavors of its own, so :app's sideload and play variants both take the one profile it produces.
    defaultConfig {
        missingDimensionStrategy("distribution", "sideload")
    }
}

baselineProfile {
    // The emulator CI starts (no Gradle managed devices).
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
}
