plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Cada compilación en GitHub sube el número de versión, así el móvil acepta la actualización
val numeroCompilacion = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.robertoferrando.avisoparada"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.robertoferrando.avisoparada"
        minSdk = 26
        targetSdk = 34
        versionCode = numeroCompilacion
        versionName = "1.0.$numeroCompilacion"
    }

    // Firma fija: así cada APK nuevo se instala encima del anterior sin borrar la configuración
    signingConfigs {
        create("propia") {
            storeFile = file("aviso-parada.jks")
            storePassword = "avisoparada"
            keyAlias = "avisoparada"
            keyPassword = "avisoparada"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("propia")
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("propia")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("org.osmdroid:osmdroid-android:6.1.18")
}
