import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

object DokandarSdk {
    const val COMPILE = 37
    const val COMPILE_MINOR = 2
    const val TARGET = 37
    const val MIN = 24
}

/** Settings shared by the app and every Android library module. */
internal fun Project.configureAndroid(android: CommonExtension) {
    android.apply {
        compileSdk {
            version = release(DokandarSdk.COMPILE) { minorApiLevel = DokandarSdk.COMPILE_MINOR }
        }
        defaultConfig.minSdk = DokandarSdk.MIN
        compileOptions.apply {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
            // kotlinx-datetime uses java.time, which API 24–25 lack.
            isCoreLibraryDesugaringEnabled = true
        }
    }
    dependencies {
        add("coreLibraryDesugaring", lib("desugar-jdk-libs"))
        add("testImplementation", lib("junit"))
    }
}

/** Compose for any Android module that draws UI. */
internal fun Project.configureCompose(android: CommonExtension) {
    pluginManager.apply(pluginId("kotlin-compose"))
    android.buildFeatures.compose = true
    dependencies {
        val bom = platform(lib("androidx-compose-bom"))
        add("implementation", bom)
        add("implementation", lib("androidx-compose-ui"))
        add("implementation", lib("androidx-compose-ui-graphics"))
        add("implementation", lib("androidx-compose-foundation"))
        add("implementation", lib("androidx-compose-material3"))
        add("implementation", lib("androidx-compose-ui-tooling-preview"))
        add("debugImplementation", lib("androidx-compose-ui-tooling"))
    }
}
