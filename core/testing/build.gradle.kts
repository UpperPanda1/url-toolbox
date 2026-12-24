// Shared test fixtures (corpora, sample URLs) and a scanner for pictures, for JVM tests. No production code.
plugins {
    alias(libs.plugins.urltoolbox.jvm.library)
}

dependencies {
    implementation(libs.zxing.core)
}
