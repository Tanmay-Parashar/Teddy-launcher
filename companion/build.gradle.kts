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
        create("teddy") {
            storeFile = rootProject.file("keystore/teddy.jks")
            storePassword = "teddy-launcher"
            keyAlias = "teddy"
            keyPassword = "teddy-launcher"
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
