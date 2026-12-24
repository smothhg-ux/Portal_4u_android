plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Bump both values for every release.
val appVersionName = "1.8.5"
val appVersionCode = 16

// Schedule API configuration. Defaults to the free Transitous instance
// (GTFS/MOTIS, no key required); override with -PscheduleApiBaseUrl=... /
// -PscheduleApiAdapter=... (or in gradle.properties / CI). An empty
// scheduleApiBaseUrl means "no source configured" (demo board).
val scheduleApiBaseUrl = (project.findProperty("scheduleApiBaseUrl") as String?) ?: "https://api.transitous.org"
val scheduleApiToken = (project.findProperty("scheduleApiToken") as String?) ?: ""
val scheduleApiTokenHeader = (project.findProperty("scheduleApiTokenHeader") as String?) ?: "Authorization"
val scheduleApiAdapter = (project.findProperty("scheduleApiAdapter") as String?) ?: "gtfs"
val scheduleApiUserAgent = (project.findProperty("scheduleApiUserAgent") as String?) ?: "PortalPasazera/$appVersionName (Android)"
val scheduleApiHeaders = (project.findProperty("scheduleApiHeaders") as String?) ?: ""

fun String.asBuildConfigValue(): String =
    "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.portalpasazera"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.portalpasazera"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("String", "SCHEDULE_API_BASE_URL", scheduleApiBaseUrl.asBuildConfigValue())
        buildConfigField("String", "SCHEDULE_API_TOKEN", scheduleApiToken.asBuildConfigValue())
        buildConfigField("String", "SCHEDULE_API_TOKEN_HEADER", scheduleApiTokenHeader.asBuildConfigValue())
        buildConfigField("String", "SCHEDULE_API_ADAPTER", scheduleApiAdapter.asBuildConfigValue())
        buildConfigField("String", "SCHEDULE_API_USER_AGENT", scheduleApiUserAgent.asBuildConfigValue())
        buildConfigField("String", "SCHEDULE_API_HEADERS", scheduleApiHeaders.asBuildConfigValue())

        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.haze)
    implementation(libs.okhttp)
    implementation("org.maplibre.gl:android-sdk:11.8.0")
    testImplementation("junit:junit:4.13.2")

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}


