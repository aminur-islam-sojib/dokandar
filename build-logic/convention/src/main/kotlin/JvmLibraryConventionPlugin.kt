import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** Pure Kotlin module with no Android imports (:core:domain). */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(pluginId("kotlin-jvm"))
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        extensions.configure<KotlinJvmProjectExtension> {
            compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        }
        dependencies {
            add("testImplementation", lib("junit"))
        }
        // Android modules test with testDebugUnitTest; give pure Kotlin modules the same name,
        // so `./gradlew testDebugUnitTest` (CI and CLAUDE.md) runs the domain tests too.
        tasks.register("testDebugUnitTest") {
            group = "verification"
            description = "Runs the unit tests (alias of test)."
            dependsOn("test")
        }
        Unit
    }
}
