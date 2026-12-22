// Settings storage (data-model.md §1): DataStore Preferences. JVM only for now, so tests need no
// Android; the app creates the store with its files directory. Becomes an Android library in M5, when
// encrypted API keys need the Android Keystore.
plugins {
    alias(libs.plugins.urltoolbox.jvm.library)
}

dependencies {
    api(projects.core.model)
    api(libs.androidx.datastore.preferences.core)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
