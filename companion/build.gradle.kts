plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.monolith.companion"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.monolith.companion"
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
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("teddy")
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
}
