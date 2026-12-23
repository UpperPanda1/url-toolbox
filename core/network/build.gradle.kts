// Every request the app makes: the redirect tracer's transport, with a guarded DNS (url-safety-engine.md §4), and
// the shorteners. The tracing rules live in :core:url; this module only makes the requests. Pure JVM, so tests need no Android.
plugins {
    alias(libs.plugins.urltoolbox.jvm.library)
    alias(libs.plugins.kover)
}

dependencies {
    api(projects.core.url)
    api(libs.okhttp)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.okhttp.mockwebserver3)
    testImplementation(libs.okhttp.tls)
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
