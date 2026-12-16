plugins {
    alias(libs.plugins.dokandar.android.feature)
}

android {
    namespace = "com.dokandar.feature.settings"
}

dependencies {
    testImplementation(libs.kotlinx.coroutines.test)
}
