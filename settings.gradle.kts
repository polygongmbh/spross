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

// why: the web app ships its own bundle (web/app/build.gradle.kts).
include(":webapp")
project(":webapp").projectDir = file("web/app")
