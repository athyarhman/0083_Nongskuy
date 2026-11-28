plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Alamat REST API.
 *
 * Nilai bawaan menunjuk ke 10.0.2.2, yaitu alias "localhost komputer" bila
 * aplikasi dijalankan di emulator Android. Untuk perangkat fisik, jalankan
 * build dengan alamat IP komputer di jaringan yang sama, contoh:
 *
 *   ./gradlew assembleDebug -PapiBaseUrl=http://192.168.1.10:3000/api/
 */
val apiBaseUrl: String = (project.findProperty("apiBaseUrl") as String?)
    ?: "http://10.0.2.2:3000/api/"

android {
    namespace = "com.nongskuy.app"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.nongskuy.app"
        minSdk = 30
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Nilai konfigurasi yang bisa dibaca dari kode Kotlin lewat BuildConfig.
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("boolean", "API_LOGGING_ENABLED", "true")
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
        }
    }
}

dependencies {
    // ---------- Android & Compose ----------
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // ---------- Navigasi (Navigation Compose) ----------
    implementation(libs.androidx.navigation.compose)

    // ---------- Penyimpanan token sesi ----------
    implementation(libs.androidx.datastore.preferences)

    // ---------- REST API: Retrofit + kotlinx.serialization ----------
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // ---------- Gambar dari internet ----------
    implementation(libs.coil.compose)

    // ---------- Location Based Service ----------
    implementation(libs.play.services.location)

    // ---------- Pengujian ----------
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
