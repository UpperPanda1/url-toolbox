plugins {
    alias(libs.plugins.urltoolbox.android.application)
    alias(libs.plugins.urltoolbox.android.compose)
    alias(libs.plugins.urltoolbox.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.upperpanda1.urltoolbox"

    defaultConfig {
        applicationId = "io.github.upperpanda1.urltoolbox"
        // Static literals: F-Droid reads these with a regex (docs/research/03-requirements.md FD-8).
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        debug {
            // Settings, About shows it, so that nobody takes a test build for the released app.
            versionNameSuffix = "-test"
        }
        release {
            // R8 full mode is AGP 9's default. Release APKs stay unsigned here: no signing config or
            // keystore lives in the repository; F-Droid and the release workflow sign them.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // F-Droid cannot verify AGP's encrypted dependency-metadata block and rejects APKs that carry it
    // (docs/research/03-requirements.md FD-7). scripts/check_apk.py guards this.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    // Every native library comes prebuilt and already stripped from an AAR (zxing-cpp, CameraX, Compose,
    // DataStore). AGP would strip them again only where an NDK is installed, so a build with and without
    // one could differ; F-Droid names stripping as a cause of non-reproducible builds. Keep them as shipped.
    packaging {
        jniLibs {
            keepDebugSymbols += "**/*.so"
        }
    }

    // One APK per ABI plus a universal one. Whether F-Droid builds the universal APK or per-ABI ones
    // (which would need version codes computed here) is decided in the M2a spike (open-questions Q14).
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }
}

dependencies {
    implementation(projects.core.barcode)
    implementation(projects.core.data)
    implementation(projects.core.database)
    implementation(projects.core.designsystem)
    implementation(projects.core.datastore)
    implementation(projects.core.network)
    implementation(projects.core.url)
    implementation(projects.core.ui)
    implementation(projects.feature.check)
    implementation(projects.feature.generator)
    implementation(projects.feature.library)
    implementation(projects.feature.scanner)
    implementation(projects.feature.settings)
    implementation(projects.feature.shortener)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3.navigation.suite)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(projects.core.screenshots)
    testImplementation(projects.core.testing)
    testImplementation(libs.okhttp)
    testImplementation(libs.okhttp.mockwebserver3)
    testImplementation(libs.okhttp.tls)
}
