plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.multimediabrowser"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.multimediabrowser"

        minSdk = 23
        targetSdk = 36

        versionCode = 25
        versionName = "1.0.0-rc21"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }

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
        viewBinding = true
    }
}
// Aurora screen pairing
dependencies {
    implementation("com.google.zxing:core:3.4.1")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}

dependencies { implementation("androidx.browser:browser:1.8.0") }
