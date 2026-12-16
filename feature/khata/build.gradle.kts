plugins {
    alias(libs.plugins.dokandar.android.feature)
}

android {
    namespace = "com.dokandar.feature.khata"
}

dependencies {
    testImplementation(libs.kotlinx.coroutines.test)
}
