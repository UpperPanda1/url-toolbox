package io.github.upperpanda1.urltoolbox.buildlogic

import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension

/** SDK levels shared by every Android module (ADR-0001, docs/design/libraries.md). */
internal object Sdk {
    const val COMPILE_MAJOR = 37

    // Compose BOM 2026.12.00 requires compileSdk 37.1 or later (measured 2026-12-19).
    const val COMPILE_MINOR = 2
    const val MIN = 26
    const val TARGET = 37
}

internal const val JVM_TOOLCHAIN = 21

/** Kotlin settings shared by Android and JVM modules. */
internal fun Project.configureKotlin() {
    extensions.configure<KotlinProjectExtension> {
        jvmToolchain(JVM_TOOLCHAIN)
    }
}

/** Lint policy: new warnings fail the build, except checks that only report newer versions,
 *  because dependency updates are deliberate and recorded in libraries.md. */
internal fun com.android.build.api.dsl.Lint.applyPolicy() {
    warningsAsErrors = true
    abortOnError = true
    checkReleaseBuilds = true
    disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable", "OldTargetApi")
}

/** Static analysis shared by every module: ktlint (formatting) and detekt (code smells), with the
 *  repository-wide detekt config in config/detekt/detekt.yml layered on detekt's defaults. */
internal fun Project.configureStaticAnalysis() {
    pluginManager.apply(libs.pluginId("ktlint"))
    pluginManager.apply(libs.pluginId("detekt"))
    extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        parallel = true
    }
}

/** JUnit 4 and assertion libraries for every module's JVM tests. */
internal fun Project.addUnitTestDependencies() {
    dependencies {
        add("testImplementation", libs.lib("junit4"))
        add("testImplementation", libs.lib("kotest-assertions"))
        add("testImplementation", libs.lib("kotlinx-coroutines-test"))
    }
}
