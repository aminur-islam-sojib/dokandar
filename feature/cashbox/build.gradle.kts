plugins {
    alias(libs.plugins.dokandar.android.feature)
}

android {
    namespace = "com.dokandar.feature.cashbox"
}

dependencies {
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.kotlinx.coroutines.test)
}
