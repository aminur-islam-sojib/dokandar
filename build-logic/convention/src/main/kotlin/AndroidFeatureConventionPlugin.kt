import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** A feature module: Compose UI, Hilt ViewModels and type-safe navigation routes.
 *  Features depend only on :core:domain and :core:designsystem. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("dokandar.android.library.compose")
        pluginManager.apply("dokandar.hilt")
        pluginManager.apply(pluginId("kotlin-serialization"))
        dependencies {
            add("implementation", project(":core:domain"))
            add("implementation", project(":core:designsystem"))
            add("implementation", lib("androidx-navigation-compose"))
            add("implementation", lib("androidx-hilt-navigation-compose"))
            add("implementation", lib("androidx-lifecycle-runtime-compose"))
            add("implementation", lib("androidx-lifecycle-viewmodel-compose"))
            add("implementation", lib("kotlinx-serialization-json"))
        }
    }
}
