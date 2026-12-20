import com.android.build.api.dsl.LibraryExtension
import io.github.upperpanda1.urltoolbox.buildlogic.Sdk
import io.github.upperpanda1.urltoolbox.buildlogic.addUnitTestDependencies
import io.github.upperpanda1.urltoolbox.buildlogic.applyPolicy
import io.github.upperpanda1.urltoolbox.buildlogic.configureKotlin
import io.github.upperpanda1.urltoolbox.buildlogic.configureStaticAnalysis
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Android library module: same SDK levels and policies as the app. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        configureStaticAnalysis()
        extensions.configure<LibraryExtension> {
            compileSdk { version = release(Sdk.COMPILE_MAJOR) { minorApiLevel = Sdk.COMPILE_MINOR } }
            defaultConfig { minSdk = Sdk.MIN }
            lint { applyPolicy() }
            testOptions { unitTests { isIncludeAndroidResources = true } }
        }
        configureKotlin()
        addUnitTestDependencies()
    }
}
