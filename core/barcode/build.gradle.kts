// Barcode decoding over zxing-cpp's Android wrapper (ADR-0002). zxing-cpp types stay inside this module:
// the rest of the app sees DecodedBarcode, so a ZXing-Java fallback would change one class.
plugins {
    alias(libs.plugins.urltoolbox.android.library)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox.core.barcode"
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    api(projects.core.model)
    api(libs.androidx.camera.core)
    implementation(libs.zxing.cpp)

    testImplementation(projects.core.payload)
    testImplementation(libs.kotest.property)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)

    androidTestImplementation(projects.core.qr)
    androidTestImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
