plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    js {
        browser {
            commonWebpackConfig { outputFileName = "spross-web.js" }
        }
        // why: its own bundle — the app's reach into kern weighs four times the numbers drill,
        // and the marketing page should not load an app it never runs.
        binaries.executable()
    }

    sourceSets {
        jsMain.dependencies {
            implementation(project(":kern"))
        }
    }
}
