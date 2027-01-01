import java.util.Locale
import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// First release navigation is opt-in; the full application remains unchanged by default.
val releaseV1 = providers.gradleProperty("dalveterReleaseV1").map {
    require(it == "true" || it == "false") { "dalveterReleaseV1 must be true or false" }
    it.toBoolean()
}.orElse(false).get()

val releaseNext = providers.gradleProperty("dalveterReleaseNext").map {
    require(it == "true" || it == "false") { "dalveterReleaseNext must be true or false" }
    it.toBoolean()
}.orElse(false).get()
require(!releaseNext || releaseV1) { "dalveterReleaseNext requires dalveterReleaseV1" }

val nativeAiEnabled = providers.gradleProperty("dalveterNativeAi").map {
    require(it == "true" || it == "false") { "dalveterNativeAi must be true or false" }
    it.toBoolean()
}.orElse(true).get()

// Only an explicitly configured, owner-controlled HTTPS gateway is enabled in a build.
// No public endpoint or credentials are bundled by default.
val weatherGatewayHost = providers.gradleProperty("dalveterWeatherGatewayHost").orElse("").get()
require(weatherGatewayHost.isEmpty() || (
    weatherGatewayHost.length <= 253 &&
    weatherGatewayHost == weatherGatewayHost.lowercase(Locale.ROOT) &&
    weatherGatewayHost.split('.').size >= 2 &&
    weatherGatewayHost.split('.').all { it.matches(Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")) } &&
    weatherGatewayHost.substringAfterLast('.').matches(Regex("[a-z]{2,63}")) &&
    weatherGatewayHost != "api.met.no" &&
    URI("https://$weatherGatewayHost/v1/weather").host == weatherGatewayHost
)) { "dalveterWeatherGatewayHost must be the verified HTTPS gateway DNS hostname" }

// GPS weather is separate from the regional endpoint and requires separately verified capability.
val weatherGatewayGpsEnabled = providers.gradleProperty("dalveterWeatherGatewayGpsEnabled").map {
    require(it == "true" || it == "false") { "dalveterWeatherGatewayGpsEnabled must be true or false" }
    it.toBoolean()
}.orElse(false).get()
require(!weatherGatewayGpsEnabled || weatherGatewayHost.isNotEmpty()) { "GPS weather requires a verified gateway host" }

// Direct public GFS point source is an explicit NEXT pilot mode. It is not owner-gateway hosting,
// and cannot silently turn on GPS or a different gateway. No public source is enabled by default.
val weatherDirectGfsEnabled = providers.gradleProperty("dalveterWeatherDirectGfsEnabled").map {
    require(it == "true" || it == "false") { "dalveterWeatherDirectGfsEnabled must be true or false" }
    it.toBoolean()
}.orElse(false).get()
require(!weatherDirectGfsEnabled || (releaseNext && weatherGatewayHost.isEmpty() && !weatherGatewayGpsEnabled)) {
    "Direct GFS requires NEXT and an empty owner gateway host with GPS disabled"
}

// Direct coarse GPS is a separate opt-in capability and can never be combined with owner MET GPS.
val weatherDirectGfsGpsEnabled = providers.gradleProperty("dalveterWeatherDirectGfsGpsEnabled").map {
    require(it == "true" || it == "false") { "dalveterWeatherDirectGfsGpsEnabled must be true or false" }
    it.toBoolean()
}.orElse(false).get()
require(!weatherDirectGfsGpsEnabled || (weatherDirectGfsEnabled && releaseNext &&
    weatherGatewayHost.isEmpty() && !weatherGatewayGpsEnabled)) {
    "Direct GFS GPS requires explicit direct GFS NEXT mode and no owner gateway GPS"
}

// Emulator-only ABI selection is opt-in. ARM64 remains the default device ABI.
val dalveterNativeAbi = providers.gradleProperty("dalveterNativeAbi").orElse("arm64-v8a").get()
require(dalveterNativeAbi in setOf("arm64-v8a", "x86_64")) {
    "dalveterNativeAbi must be arm64-v8a or x86_64"
}
require(nativeAiEnabled || dalveterNativeAbi == "arm64-v8a") {
    "x86_64 is only meaningful with native AI enabled"
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

android {
    buildTypes {
        getByName("debug") {
            applicationIdSuffix = if (releaseNext) ".weatherpreview" else if (releaseV1) ".v1pilot" else ".acceptancepilot"
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    namespace = "ru.dikora.app"
    compileSdk = 35
    if (nativeAiEnabled) ndkVersion = "26.3.11579264"

    defaultConfig {
        applicationId = "ru.dikora.app"
        minSdk = 26
        targetSdk = 35
        versionCode = if (releaseNext) 30 else if (releaseV1) 4 else 2
        versionName = if (releaseNext) "1.0.27" else if (releaseV1) "1.0.1" else "1.1.0"
        buildConfigField("boolean", "DALVETER_RELEASE_V1", releaseV1.toString())
        buildConfigField("boolean", "DALVETER_RELEASE_NEXT", releaseNext.toString())
        buildConfigField("String", "DALVETER_WEATHER_GATEWAY_HOST", "\"$weatherGatewayHost\"")
        buildConfigField("boolean", "DALVETER_WEATHER_GATEWAY_GPS_ENABLED", weatherGatewayGpsEnabled.toString())
        buildConfigField("boolean", "DALVETER_WEATHER_DIRECT_GFS_ENABLED", weatherDirectGfsEnabled.toString())
        buildConfigField("boolean", "DALVETER_WEATHER_DIRECT_GFS_GPS_ENABLED", weatherDirectGfsGpsEnabled.toString())

        if (nativeAiEnabled) ndk {
            abiFilters += listOf(dalveterNativeAbi)
        }

        if (nativeAiEnabled) externalNativeBuild {
            cmake {
                arguments += listOf(
                    "-DANDROID_STL=c++_static",
                    "-DDALVETER_OFFLINE_BUILD=ON"
                )
                cppFlags += "-std=c++17"
            }
        }
    }

    if (nativeAiEnabled) externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs {
            useLegacyPackaging = false
        }
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Gradle offline mode does not automatically govern Robolectric's own resolver.
            if (gradle.startParameter.isOffline) {
                it.systemProperty("robolectric.offline", "true")
                providers.environmentVariable("DV_ROBOLECTRIC_DIR").orNull?.let { dir ->
                    it.systemProperty("robolectric.dependency.dir", file(dir).absolutePath)
                }
            } else {
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    providers.gradleProperty("robolectricRepoUrl")
                        .orElse("https://repo.maven.apache.org/maven2")
                        .get()
                )
                it.systemProperty("robolectric.dependency.repo.id", "central")
            }
            it.jvmArgs("-Djava.net.preferIPv4Stack=true")
        }
    }
    lint {
        disable += listOf("ProduceStateDoesNotAssignValue")
    }
}

// The explicit no-native configuration is for local debug/testing only.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        if (!nativeAiEnabled || dalveterNativeAbi != "arm64-v8a") variant.enable = false
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.ui.core)
    implementation(libs.compose.animation)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)

    implementation(libs.mapsforge.core)
    implementation(libs.mapsforge.engine)
    implementation(libs.mapsforge.reader)
    implementation(libs.mapsforge.themes)
    implementation(libs.mapsforge.android)
    implementation(libs.androidsvg)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.compose.ui.test.junit)

    testImplementation(libs.robolectric)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
}


// CI diagnosis: surface test stdout (MAP-FIXTURE probes) and failure causes in gradle.log.
tasks.withType<Test> {
    // Limit the lifetime of Robolectric / native Compose state in the full suite.
    // Keep an explicit fork policy supplied by a lab init script.
    if (forkEvery == 0L) forkEvery = 16L
    testLogging {
        showStandardStreams = true
        showExceptions = true
        showCauses = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
