plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.urltoolbox.android.compose)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.core.designsystem"
}

dependencies {
    testImplementation(projects.core.screenshots)
}
