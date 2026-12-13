plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.androidx.room) apply false
    // Baseline Profile: producer in :baselineprofile, consumer in :app (see .github/workflows/baseline-profile.yml).
    alias(libs.plugins.androidx.baselineprofile) apply false
    // Static analysis; applied to each Kotlin module by the convention plugins (configureDetekt).
    alias(libs.plugins.detekt) apply false
    // Fails the build when the module structure in CLAUDE.md is broken.
    id("boratreino.module-rules")
}
