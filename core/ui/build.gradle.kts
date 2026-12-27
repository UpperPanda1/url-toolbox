plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.urltoolbox.android.compose)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.core.ui"
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    api(projects.core.designsystem)
    api(projects.core.model)
    api(projects.core.payload)
    api(projects.core.qr)
    api(projects.core.url)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)

    testImplementation(projects.core.screenshots)
    testImplementation(projects.core.testing)
    testImplementation(libs.kotest.property)
    testImplementation(libs.okhttp)

    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
