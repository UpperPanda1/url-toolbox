// The Library tab: a list of everything saved, by day. Folders, tags and search join it in M3.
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
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.activity.compose)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp)
}
