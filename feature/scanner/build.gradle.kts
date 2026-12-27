// The Scan tab: camera, pictures and the result of a scan. CameraX stays in the camera package; the rules that
// decide what to read, and when, are plain Kotlin beside it.
plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.urltoolbox.android.compose)
    alias(libs.plugins.urltoolbox.hilt)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.feature.scanner"
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    implementation(projects.core.barcode)
    implementation(projects.core.data)
    implementation(projects.core.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(projects.core.screenshots)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.rules)
}
