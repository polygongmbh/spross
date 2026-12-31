import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.skie)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    jvmToolchain(21)

    jvm()

    androidLibrary {
        namespace = "net.spross.kern"
        compileSdk = libs.versions.compileSdk.get().toInt()
        minSdk = libs.versions.minSdk.get().toInt()
    }

    js {
        browser()
        // why: one webpack bundle (jsBrowserDistribution) is what web/ deploys —
        // the marketing page loads it as a single classic script, no module graph.
        binaries.executable()
    }

    // why: no watchOS targets — nothing links Kotlin on the watch,
    // and the unused slices would cost every kern-edit rebuild about half again.
    val xcf = XCFramework("SprossKern")
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { target ->
        target.binaries.framework {
            baseName = "SprossKern"
            isStatic = true
            xcf.add(this)
        }
    }

    // why: the sync client (net.spross.kern.sync, blocking on its transport) runs on the phones and the JVM
    // the server and its tests build against — "app" keeps it out of the JS bundle.
    // The wire's constants and input reading (SyncProtocol, SyncInput) are common: the web page speaks the same wire.
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("app") {
                group("jdk") {
                    withJvm()
                    withCompilations { it.platformType == org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType.androidJvm }
                }
                group("ios") { withIos() }
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    // why: Kotlin 2.4.10's classpath-snapshot IC drops untouched test classes after KMP signature edits;
    // kern is small enough that a clean JVM compile is fast, and Gradle still skips it UP-TO-DATE.
    incremental = false
}

tasks.named<Test>("jvmTest") {
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)

    // why: the palette-parity, layer-boundary and catalog lints read these
    // trees and stylesheets as text, which Gradle cannot see from the classpath — without
    // naming them the task reports up-to-date after a Swift, CSS or catalog edit, and the
    // gate silently stops running for exactly the change it guards. The layer gate reads
    // BOTH app trees whole, which is why these are the roots rather than the design and ui
    // packages the palette check alone would need.
    inputs.files(
        rootProject.fileTree("apple/App/Sources"),
        rootProject.fileTree("android/src/main"),
        rootProject.fileTree("apple/Shared/Sources"),
        rootProject.fileTree("apple/Watch/Sources"),
        rootProject.fileTree("apple/Widgets/Sources"),
        rootProject.fileTree("apple/WatchWidgets/Sources"),
        rootProject.fileTree("catalog") { exclude("audio/**") },
        rootProject.file("web/site.css"),
        rootProject.file("marketing/print/print.css"),
    ).withPathSensitivity(PathSensitivity.RELATIVE)
}
