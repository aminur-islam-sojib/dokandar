plugins {
    alias(libs.plugins.dokandar.android.compose.library)
}

android {
    namespace = "com.dokandar.core.designsystem"
}

dependencies {
    // The keypad uses Calculator keys and BnFormat digits; the date picker takes kotlinx LocalDate.
    implementation(project(":core:domain"))
}
