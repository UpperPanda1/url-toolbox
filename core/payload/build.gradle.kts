// What a scanned or generated code says: parse its text into a typed payload, and build text from one
// (architecture.md §3). Pure Kotlin/JVM, so every rule is a fast JVM test; used by the scanner (M2b)
// and the QR maker (M4).
plugins {
    alias(libs.plugins.urltoolbox.jvm.library)
    alias(libs.plugins.kover)
}

dependencies {
    api(projects.core.model)
    testImplementation(libs.kotest.property)
    // A second reader for what is written here (OtherReadersTest).
    testImplementation(libs.zxing.core)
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
