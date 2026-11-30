pluginManagement {
    repositories {
        // Google's mirror of Maven Central first (faster, and Central sometimes 404s through proxies).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        // Google's mirror of Maven Central first (faster, and Central sometimes 404s through proxies).
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        google()
        mavenCentral()
    }
}
rootProject.name = "MoonAction"
include(":core")
include(":game")
// The Android app needs the Android SDK (always present on CI); the pure-Kotlin rules engine builds anywhere.
val sdk = System.getenv("ANDROID_HOME") ?: System.getenv("ANDROID_SDK_ROOT")
    ?: file("local.properties").takeIf { it.exists() }?.readLines()?.firstOrNull { it.startsWith("sdk.dir=") }?.removePrefix("sdk.dir=")
if (sdk != null && file(sdk).exists()) include(":app")
