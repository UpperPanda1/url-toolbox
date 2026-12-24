// Makes QR codes: text into squares (ZXing core), squares into pixels (our own drawing). Pure Kotlin/JVM, so every
// look is read back by fast tests, and modules that show a code don't get :core:barcode's CameraX with it.
plugins {
    alias(libs.plugins.urltoolbox.jvm.library)
    alias(libs.plugins.kover)
}

dependencies {
    api(projects.core.model)
    implementation(libs.zxing.core)

    testImplementation(projects.core.payload)
    testImplementation(libs.kotest.property)
}

kover {
    reports {
        verify {
            rule {
                minBound(90)
            }
        }
    }
}
