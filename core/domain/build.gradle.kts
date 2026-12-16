plugins {
    alias(libs.plugins.dokandar.jvm.library)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.datetime)
    testImplementation(libs.kotlinx.coroutines.test)
}
