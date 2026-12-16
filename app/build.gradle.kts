plugins {
    alias(libs.plugins.dokandar.android.application)
    alias(libs.plugins.dokandar.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.dokandar.app"

    defaultConfig {
        // Fixed for good once the first Play release ships.
        applicationId = "com.dokandar"
        versionCode = 1
        versionName = "0.1.0"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // ./gradlew :app:testDebugUnitTest -Pscreenshots writes PNGs to app/build/screenshots
                if (project.hasProperty("screenshots")) {
                    test.systemProperty("roborazzi.test.record", "true")
                }
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:platform"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:khata"))
    implementation(project(":feature:cashbox"))
    implementation(project(":feature:stock"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
