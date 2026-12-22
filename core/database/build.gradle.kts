// The library's Room 3 database (data-model.md §2, ADR-0004) on the platform SQLite through
// AndroidSQLiteDriver: FTS4 without shipping a bundled SQLite per ABI. Room types stay in this module and
// :core:data; screens see the models in :core:model.
plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.core.database"
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

room3 {
    // Committed: every later schema change is a migration checked against these files (data-model.md §7).
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(libs.androidx.room3.runtime)
    api(libs.androidx.sqlite.framework)
    implementation(libs.kotlinx.coroutines.core)
    ksp(libs.androidx.room3.compiler)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.turbine)

    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
