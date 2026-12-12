plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.hunter.system"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.hunter.system"
        minSdk = 26
        targetSdk = 34
        versionCode = 9
        versionName = "0.7.0"
    }

    // A fixed signing key, so every build can be installed over the previous one.
    // (GitHub makes a new random debug key on each run, which makes Android refuse the update.)
    signingConfigs {
        getByName("debug") {
            storeFile = file("hunter-debug.keystore")
            storePassword = "android"
            keyAlias = "hunter"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.core:core-ktx:1.13.1")
    // Reads steps and workouts that Samsung Health syncs into Health Connect.
    implementation("androidx.health.connect:connect-client:1.1.0-alpha07")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
