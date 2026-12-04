plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.getulio.waketag"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.getulio.waketag"
        minSdk = 27
        targetSdk = 34
        versionCode = 1
        versionName = "0.1"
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
}

dependencies {
    // Lector de QR (ZXing). El resto del proyecto usa solo APIs de la plataforma, sin AndroidX.
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
