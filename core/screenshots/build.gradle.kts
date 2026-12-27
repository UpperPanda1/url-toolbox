// Recording screens in tests, and what every recorded screen has to pass for people who listen or need big targets.
// Only ever used by tests: nothing in the app depends on it.
plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.urltoolbox.android.compose)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.core.screenshots"
    // All of it is for tests; lint can't know that of a module's main source.
    lint.disable += "VisibleForTests"
}

dependencies {
    implementation(libs.accessibility.test.framework)
    implementation(libs.androidx.compose.ui.test.junit4)
    implementation(libs.androidx.test.core)
    implementation(libs.robolectric)
    api(libs.roborazzi)
    api(libs.roborazzi.compose)
}
