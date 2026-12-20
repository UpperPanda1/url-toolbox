// The offline URL engine: extraction, parsing, cleaning, lookalike detection, verdicts.
// Pure Kotlin/JVM: no Android dependency (CLAUDE.md, code conventions).
plugins {
    alias(libs.plugins.urltoolbox.jvm.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kover)
}

dependencies {
    api(projects.core.model)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(projects.core.testing)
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
