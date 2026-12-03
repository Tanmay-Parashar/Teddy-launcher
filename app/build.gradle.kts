plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.monolith.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.monolith.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }

    signingConfigs {
        // CI injects the real key through environment variables (see docs/SIGNING.md).
        // Without them, builds fall back to the key in keystore/ so local builds still work.
        create("teddy") {
            storeFile = System.getenv("KEYSTORE_FILE")?.let { file(it) } ?: rootProject.file("keystore/teddy.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "teddy-launcher"
            keyAlias = System.getenv("KEY_ALIAS") ?: "teddy"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "teddy-launcher"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("teddy")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            signingConfig = signingConfigs.getByName("teddy")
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
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
