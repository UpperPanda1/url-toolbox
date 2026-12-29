// Scans in, saved scans out: the scan repository over Room and the use case the scanner calls
// (architecture.md §3). Room types stop here; screens get :core:model and :core:payload types.
plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.core.data"
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    api(projects.core.model)
    api(projects.core.payload)
    api(projects.core.qr)
    api(projects.core.url)
    api(projects.core.datastore)
    implementation(projects.core.database)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.javax.inject)

    testImplementation(projects.core.testing)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.turbine)
    testImplementation(libs.kotest.property)
    testImplementation(libs.okhttp)

    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
