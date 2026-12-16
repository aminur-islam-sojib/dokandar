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
    android.lint.apply {
        abortOnError = true
        // Warnings fail the build on CI (GitHub Actions sets CI=true); locally they are reported.
        warningsAsErrors = providers.environmentVariable("CI").isPresent
        lintConfig = rootProject.file("lint.xml")
    }
    // Modules with no tests yet (feature stubs) must not fail the build.
    tasks.withType(org.gradle.api.tasks.testing.Test::class.java).configureEach { failOnNoDiscoveredTests.set(false) }
    dependencies {
        add("coreLibraryDesugaring", lib("desugar-jdk-libs"))
        add("testImplementation", lib("junit"))
    }
}

/** Compose for any Android module that draws UI. */
internal fun Project.configureCompose(android: CommonExtension) {
    pluginManager.apply(pluginId("kotlin-compose"))
    android.buildFeatures.compose = true
    android.testOptions.unitTests.apply {
        // Robolectric renders Compose on the JVM, for UI and screenshot tests.
        isIncludeAndroidResources = true
        all { test ->
            // ./gradlew testDebugUnitTest -Pscreenshots writes PNGs to <module>/build/screenshots
            if (hasProperty("screenshots")) test.systemProperty("roborazzi.test.record", "true")
        }
    }
    dependencies {
        val bom = platform(lib("androidx-compose-bom"))
        add("implementation", bom)
        add("implementation", lib("androidx-compose-ui"))
        add("implementation", lib("androidx-compose-ui-graphics"))
        add("implementation", lib("androidx-compose-foundation"))
        add("implementation", lib("androidx-compose-material3"))
        add("implementation", lib("androidx-compose-ui-tooling-preview"))
        add("debugImplementation", lib("androidx-compose-ui-tooling"))
        add("debugImplementation", lib("androidx-compose-ui-test-manifest"))
        add("testImplementation", bom)
        add("testImplementation", lib("androidx-compose-ui-test-junit4"))
        add("testImplementation", lib("androidx-test-ext-junit"))
        add("testImplementation", lib("robolectric"))
        add("testImplementation", lib("roborazzi"))
        add("testImplementation", lib("roborazzi-compose"))
    }
}
