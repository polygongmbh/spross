plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    js {
        browser {
            commonWebpackConfig { outputFileName = "review-kern.js" }
        }
        // why: its own bundle — the session engine weighs four times the numbers drill,
        // and the marketing page should not load a review round it never runs.
        binaries.executable()
    }

    sourceSets {
        jsMain.dependencies {
            implementation(project(":kern"))
        }
    }
}
