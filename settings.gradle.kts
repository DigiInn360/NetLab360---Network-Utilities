pluginManagement {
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
    // Stable dependency update reporting; see the root build script for the
    // release-only candidate filter. This plugin is settings-scoped so it also
    // sees plugin versions and the Gradle wrapper.
    id("io.github.ben-manes.versions.settings") version "0.67.0"
    // Downloads the JDK 21 toolchain on machines that only have another JDK installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "NetLab360"

include(":app")
include(":core-network")
include(":core-domain")
include(":okhttp-bounded")
project(":okhttp-bounded").projectDir = file("third_party/okhttp")
