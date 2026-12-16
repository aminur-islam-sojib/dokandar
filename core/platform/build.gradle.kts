plugins {
    alias(libs.plugins.dokandar.android.library)
    alias(libs.plugins.dokandar.hilt)
}

android {
    namespace = "com.dokandar.core.platform"
    // Contact and photo tests run on the JVM under Robolectric.
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
