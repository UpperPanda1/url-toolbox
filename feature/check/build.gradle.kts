plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.urltoolbox.android.compose)
    alias(libs.plugins.urltoolbox.hilt)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.feature.check"
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.ui)
    implementation(projects.core.url)
    implementation(projects.core.datastore)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(projects.core.screenshots)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp)
}
