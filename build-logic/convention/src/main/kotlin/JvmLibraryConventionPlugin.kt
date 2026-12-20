import io.github.upperpanda1.urltoolbox.buildlogic.addUnitTestDependencies
import io.github.upperpanda1.urltoolbox.buildlogic.configureKotlin
import io.github.upperpanda1.urltoolbox.buildlogic.configureStaticAnalysis
import io.github.upperpanda1.urltoolbox.buildlogic.libs
import io.github.upperpanda1.urltoolbox.buildlogic.pluginId
import org.gradle.api.Plugin
import org.gradle.api.Project

/** Pure Kotlin/JVM module (no Android): used by :core:model and :core:url. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(libs.pluginId("kotlin-jvm"))
        configureStaticAnalysis()
        configureKotlin()
        addUnitTestDependencies()
    }
}
