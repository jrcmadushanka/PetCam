@file:Suppress("UnstableApiUsage")

pluginManagement {
    includeBuild("build-logic")

    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "PetCam"

include(":app")
include(":domain")
include(":core:model")
include(":core:designsystem")
include(":core:common")
include(":core:ui")
include(":core:testing")
include(":data:camera")
include(":data:media")
include(":data:audio")
include(":data:settings")
include(":data:share")
include(":feature:camera")
include(":feature:gallery")
include(":feature:mediaviewer")
include(":feature:settings")
include(":benchmark")
