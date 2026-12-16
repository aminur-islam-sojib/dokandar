plugins {
    alias(libs.plugins.dokandar.android.library)
    alias(libs.plugins.dokandar.hilt)
}

android {
    namespace = "com.dokandar.core.platform"
}

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.androidx.appcompat)
}
