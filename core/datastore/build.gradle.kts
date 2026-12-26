// Settings and the person's own API keys (data-model.md §1): DataStore Preferences. Pure Kotlin, so tests need no Android
// and check_min_api.py looks at it; the few lines that need the Android Keystore are in :core:data (KeystoreBox).
plugins {
    alias(libs.plugins.urltoolbox.jvm.library)
}

dependencies {
    api(projects.core.model)
    api(libs.androidx.datastore.preferences.core)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
