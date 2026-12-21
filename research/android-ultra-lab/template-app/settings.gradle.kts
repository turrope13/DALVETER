// Standalone template project for a NEW Android app (ARENA Android Ultra Lab).
// Versions are the ones proven by the DALVETER CI builds of 2026-12-21.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        // Fallback mirror of Maven Central (Google CDN), used only when the
        // primary repositories are unreachable.
        maven {
            name = "MavenCentralGoogleCdnMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2")
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            name = "MavenCentralGoogleCdnMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2")
        }
    }
}

rootProject.name = "NewAppTemplate"
include(":app")
