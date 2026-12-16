plugins {
    alias(libs.plugins.dokandar.android.library)
    alias(libs.plugins.dokandar.hilt)
}

android {
    namespace = "com.dokandar.core.data"
}

dependencies {
    implementation(project(":core:domain"))
    // Room, SQLCipher and DataStore arrive in M1.2 and M1.3.
}
