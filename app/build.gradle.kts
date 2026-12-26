import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Alamat REST API.
 *
 * Bawaan memakai 127.0.0.1 karena gradle task `adbReverseBackend` di bawah
 * meneruskan port 3000 dari emulator/perangkat ke komputer lewat adb, sehingga
 * backend di komputer dapat diakses tanpa bergantung pada Windows Firewall.
 *
 * Untuk perangkat fisik atau bila ingin memakai alamat emulator standar,
 * jalankan build dengan alamat yang diinginkan, contoh:
 *
 *   ./gradlew assembleDebug -PapiBaseUrl=http://10.0.2.2:3000/api/
 *   ./gradlew assembleDebug -PapiBaseUrl=http://192.168.1.10:3000/api/
 */
val apiBaseUrl: String = (project.findProperty("apiBaseUrl") as String?)
    ?: "http://127.0.0.1:3000/api/"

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

/**
 * Meneruskan port 3000 dari setiap emulator/perangkat yang terhubung ke
 * komputer (`adb reverse tcp:3000 tcp:3000`).
 *
 * Tujuannya agar aplikasi dengan API bawaan `http://127.0.0.1:3000/api/`
 * langsung dapat menjangkau backend Node.js saat dijalankan dari Android
 * Studio, tanpa perlu mengubah aturan Windows Firewall.
 *
 * Task ini tidak pernah menggagalkan build: bila adb atau perangkat belum
 * tersedia, hanya pesan informasi yang dicetak.
 */
// Dibaca saat konfigurasi karena configuration cache melarang akses `project`
// pada saat eksekusi task.
val nongskuyRootDir: String = project.rootDir.absolutePath

val adbReverseBackend = tasks.register("adbReverseBackend") {
    group = "nongskuy"
    description = "Meneruskan port 3000 perangkat ke komputer melalui adb reverse."

    doLast {
        // Menentukan lokasi adb: dari local.properties, variabel lingkungan, atau PATH.
        val adbPath: String? = run {
            val exeName = if (System.getProperty("os.name").lowercase().contains("win")) "adb.exe" else "adb"

            val fromLocalProperties: String? = run {
                val file = File(nongskuyRootDir, "local.properties")
                if (!file.exists()) return@run null
                val properties = Properties()
                file.inputStream().use { properties.load(it) }
                val sdk = properties.getProperty("sdk.dir") ?: return@run null
                File(sdk, "platform-tools/$exeName")
                    .takeIf { it.exists() }?.absolutePath
            }

            val fromEnv: String? = listOf("ANDROID_HOME", "ANDROID_SDK_ROOT")
                .mapNotNull { System.getenv(it) }
                .map { File(File(it), "platform-tools/$exeName") }
                .firstOrNull { it.exists() }
                ?.absolutePath

            fromLocalProperties ?: fromEnv ?: exeName.takeIf { candidate ->
                // Terakhir: berharap adb tersedia di PATH.
                runCatching {
                    ProcessBuilder(candidate, "version").redirectErrorStream(true).start().waitFor() == 0
                }.getOrDefault(false)
            }
        }

        if (adbPath == null) {
            logger.lifecycle(
                "[nongskuy] adb tidak ditemukan. Jalankan manual: adb reverse tcp:3000 tcp:3000",
            )
            return@doLast
        }

        val serials = runCatching {
            val process = ProcessBuilder(adbPath, "devices").redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            output.lineSequence()
                .mapNotNull { line ->
                    val parts = line.trim().split(Regex("\\s+"))
                    parts.firstOrNull()?.takeIf { parts.size >= 2 && parts[1] == "device" }
                }
                .toList()
        }.getOrDefault(emptyList())

        if (serials.isEmpty()) {
            logger.lifecycle(
                "[nongskuy] Tidak ada emulator/perangkat aktif. Jalankan emulator lalu build ulang, " +
                    "atau jalankan manual: adb reverse tcp:3000 tcp:3000",
            )
            return@doLast
        }

        serials.forEach { serial ->
            val exitCode = runCatching {
                ProcessBuilder(adbPath, "-s", serial, "reverse", "tcp:3000", "tcp:3000")
                    .redirectErrorStream(true)
                    .start()
                    .waitFor()
            }.getOrDefault(-1)

            if (exitCode == 0) {
                logger.lifecycle("[nongskuy] adb reverse tcp:3000 aktif untuk $serial")
            } else {
                logger.lifecycle("[nongskuy] adb reverse gagal untuk $serial")
            }
        }
    }
}

// Dijalankan otomatis setiap kali proyek dibangun dari Android Studio.
tasks.named("preBuild").configure { dependsOn(adbReverseBackend) }
