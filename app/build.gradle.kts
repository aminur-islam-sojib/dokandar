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

    // Per-app language (F20): AGP writes locales_config.xml from values/ (bn) and values-en/.
    androidResources {
        generateLocaleConfig = true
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
    // DokandarApplication sets up WorkManager with Hilt's worker factory and schedules the purge.
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    implementation(project(":core:designsystem"))
    implementation(project(":feature:khata"))
    implementation(project(":feature:cashbox"))
    implementation(project(":feature:stock"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
}

dependencies {
    // Full-app tests with an in-memory database in place of SQLCipher.
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    testImplementation(libs.androidx.room.runtime)
    testImplementation(libs.androidx.datastore.preferences)
}
