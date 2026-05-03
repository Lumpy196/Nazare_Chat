pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
    }
    plugins {
        id("com.android.application") version "8.7.3"
        id("com.android.library") version "8.7.3"
        id("org.jetbrains.kotlin.android") version "2.1.0"
        id("org.jetbrains.kotlin.jvm") version "2.1.0"
        id("org.jetbrains.kotlin.plugin.compose") version "2.1.0"
        id("com.google.dagger.hilt.android") version "2.53.1"
        id("com.google.devtools.ksp") version "2.1.0-1.0.29"
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "NazareAssistant"

include(":app")
include(":core:core-common")
include(":core:core-model")
include(":core:core-network")
include(":core:core-database")
include(":core:core-observability")
include(":core:core-provider")
include(":feature:feature-chat")
include(":feature:feature-history")
include(":feature:feature-settings")
