pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "dokandar"

include(":app")
include(":core:domain")
include(":core:data")
include(":core:platform")
include(":core:designsystem")
include(":feature:khata")
include(":feature:cashbox")
include(":feature:stock")
include(":feature:settings")
