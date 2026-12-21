// ARENA Android Ultra Lab: maven-central.storage-download.googleapis.com is
// Google's official CDN mirror of Maven Central (same artifacts as
// repo1.maven.org; already used by scripts/ci/cache-robolectric-sdks.sh).
// Declared last so it only serves as a fallback when the primary hosts
// are unreachable; primary repositories keep priority for every artifact.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven {
            name = "MavenCentralGoogleCdnMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2")
            content { includeGroupByRegex(".*") }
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
            content { includeGroupByRegex(".*") }
        }
    }
}

rootProject.name = "DALVETER"
include(":app")
