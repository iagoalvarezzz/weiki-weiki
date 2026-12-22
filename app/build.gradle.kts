plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// En GitHub Actions cada build sube el número de versión (WAKETAG_BUILD_NUMBER, que calcula el
// workflow); así Android acepta la actualización encima de la versión instalada sin desinstalar.
val buildNumber = System.getenv("WAKETAG_BUILD_NUMBER")?.toIntOrNull() ?: 1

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

    // Firma de las versiones publicadas: siempre la misma clave, para que Android acepte cada
    // actualización encima de la anterior sin desinstalar. La clave no está en el repositorio:
    // en GitHub Actions llega desde los secretos WAKETAG_KEYSTORE_B64 y WAKETAG_KEYSTORE_PASSWORD
    // (ver .github/workflows/build.yml). Sin ellos (tu ordenador, o una pull request) se firma
    // con la clave de depuración de la máquina: el APK funciona, pero no se instala encima de
    // la versión de Releases.
    val keystoreFile = System.getenv("WAKETAG_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    val keystorePassword = System.getenv("WAKETAG_KEYSTORE_PASSWORD")
    if (keystoreFile != null && !keystorePassword.isNullOrEmpty()) {
        signingConfigs {
            getByName("debug") {
                storeFile = keystoreFile
                storePassword = keystorePassword
                keyAlias = "waketag"
                keyPassword = keystorePassword
            }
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
    // org.json viene con Android, pero en las pruebas en el ordenador solo hay stubs vacíos.
    testImplementation("org.json:json:20240303")
}
