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
    // Receipt images use the Hind Siliguri fonts and the light palette.
    implementation(project(":core:designsystem"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    // PurgeWorker (R-D2).
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.work.testing)
}
