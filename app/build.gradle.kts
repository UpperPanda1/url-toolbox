plugins {
    alias(libs.plugins.urltoolbox.android.application)
    alias(libs.plugins.urltoolbox.android.compose)
    alias(libs.plugins.urltoolbox.hilt)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox"

    defaultConfig {
        applicationId = "io.github.upperpanda1.urltoolbox"
        // Static literals: F-Droid reads these with a regex (docs/research/03-requirements.md FD-8).
        versionCode = 1
        versionName = "0.0.1"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
}
