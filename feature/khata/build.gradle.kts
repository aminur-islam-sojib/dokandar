plugins {
    alias(libs.plugins.dokandar.android.feature)
}

android {
    namespace = "com.dokandar.feature.khata"
    // Message templates are checked against the real string resources under Robolectric.
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
