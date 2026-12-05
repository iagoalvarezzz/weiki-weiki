plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// En GitHub Actions cada build sube el número de versión; así Android acepta la actualización
// encima de la versión instalada sin desinstalar (y sin perder la configuración).
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.getulio.waketag"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.getulio.waketag"
        minSdk = 27
        targetSdk = 34
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
    }

    // Clave fija dentro del repo. Sin ella, cada máquina (y cada ejecución de CI) firma con una
    // clave de depuración distinta y el móvil rechaza instalar una versión encima de otra.
    // No es un secreto real: solo identifica esta app instalada a mano, fuera de Play.
    signingConfigs {
        getByName("debug") {
            storeFile = file("signing/waketag.keystore")
            storePassword = "waketag"
            keyAlias = "waketag"
            keyPassword = "waketag"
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
}

dependencies {
    // Lector de QR (ZXing). El resto del proyecto usa solo APIs de la plataforma, sin AndroidX.
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    testImplementation("junit:junit:4.13.2")
}
