plugins {
    alias(libs.plugins.dokandar.android.feature)
}

android {
    namespace = "com.dokandar.feature.khata"
}

dependencies {
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.kotlinx.coroutines.test)
}
