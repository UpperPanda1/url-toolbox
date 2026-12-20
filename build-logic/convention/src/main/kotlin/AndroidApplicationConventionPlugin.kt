import com.android.build.api.dsl.ApplicationExtension
import io.github.upperpanda1.urltoolbox.buildlogic.Sdk
import io.github.upperpanda1.urltoolbox.buildlogic.addUnitTestDependencies
import io.github.upperpanda1.urltoolbox.buildlogic.applyPolicy
import io.github.upperpanda1.urltoolbox.buildlogic.configureKotlin
import io.github.upperpanda1.urltoolbox.buildlogic.configureStaticAnalysis
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android application module: SDK levels, Kotlin (AGP 9 built-in), lint policy, ktlint. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        configureStaticAnalysis()
        extensions.configure<ApplicationExtension> {
            compileSdk { version = release(Sdk.COMPILE_MAJOR) { minorApiLevel = Sdk.COMPILE_MINOR } }
            defaultConfig {
                minSdk = Sdk.MIN
                targetSdk = Sdk.TARGET
            }
            lint { applyPolicy() }
            testOptions { unitTests { isIncludeAndroidResources = true } }
        }
        configureKotlin()
        addUnitTestDependencies()
    }
}
