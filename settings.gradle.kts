rootProject.name = "spross"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

include(":kern")
include(":android")
include(":server")

// why: the browser review round ships its own bundle (web/review/build.gradle.kts).
include(":review")
project(":review").projectDir = file("web/review")
