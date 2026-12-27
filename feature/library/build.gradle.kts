// The Library tab: everything saved, by day, folder or tag, and the card that puts it there.
plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.urltoolbox.android.compose)
    alias(libs.plugins.urltoolbox.hilt)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.feature.library"
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(projects.core.screenshots)
    testImplementation(projects.core.testing)
    testImplementation(libs.turbine)
    testImplementation(libs.kotest.property)
    testImplementation(libs.okhttp)
}
