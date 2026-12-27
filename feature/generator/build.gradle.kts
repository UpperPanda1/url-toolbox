// The Make tab's QR codes (ui-build-plan.md §7). Encoding and drawing are in :core:qr, the code on screen and what
// happens to its picture in :core:ui, because the Library shows made codes, too.
plugins {
    alias(libs.plugins.urltoolbox.android.library)
    alias(libs.plugins.urltoolbox.android.compose)
    alias(libs.plugins.urltoolbox.hilt)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.feature.generator"
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.ui)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(projects.core.screenshots)
    testImplementation(projects.core.testing)
    testImplementation(libs.kotest.property)
    testImplementation(libs.okhttp)
}
