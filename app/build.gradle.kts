plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.ezrecipe.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ezrecipe.app"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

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
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.material)

    // Activity & Lifecycle
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.runtime.compose)

    // Compose BOM
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.foundation)
    debugImplementation(libs.compose.ui.tooling)

    // Navigation
    implementation(libs.navigation.compose)

    // DataStore
    implementation(libs.datastore.preferences)

    // ML Kit Text Recognition v2
    implementation(libs.mlkit.text.recognition)

    // ML Kit GenAI Inference (on-device Gemini Nano)
    // NOTE: This is the experimental SDK for on-device AI via Android AICore.
    // If this artifact is unavailable, use the AICore direct API or check for
    // the latest stable artifact name from Google's ML Kit releases.
    implementation(libs.mlkit.genai.inference)

    // Play Services Tasks (needed for ML Kit Task API with coroutines)
    implementation(libs.play.services.tasks)
    implementation(libs.kotlinx.coroutines.play.services)

    // NanoHTTPD local server
    implementation(libs.nanohttpd)

    // Jsoup HTML parsing
    implementation(libs.jsoup)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Kotlin Serialization JSON
    implementation(libs.kotlinx.serialization.json)

    // Coil image loading
    implementation(libs.coil.compose)
}
