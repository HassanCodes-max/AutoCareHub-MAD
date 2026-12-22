// Top-level build file. Plugins are declared here once ("apply false")
// and applied in the app module's build.gradle.kts.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.google.services) apply false
    // Not applied: only pins the Kotlin version that AGP's built-in Kotlin support uses.
    alias(libs.plugins.kotlin.android) apply false
}
