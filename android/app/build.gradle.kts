import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Kunci rilis disimpan di luar repo; tanpa keystore.properties hanya build debug yang bisa dibuat.
val kunci = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f -> Properties().apply { f.inputStream().use(::load) } }

android {
    namespace = "id.keuangan"
    compileSdk = 36
    defaultConfig {
        applicationId = "id.keuangan"
        minSdk = 26
        targetSdk = 36
        versionCode = 9
        versionName = "0.3.1"
    }
    if (kunci != null) {
        signingConfigs.create("rilis") {
            storeFile = file(kunci.getProperty("storeFile"))
            storePassword = kunci.getProperty("storePassword")
            keyAlias = kunci.getProperty("keyAlias")
            keyPassword = kunci.getProperty("keyPassword")
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("rilis")
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.08.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.work:work-runtime-ktx:2.11.2")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    testImplementation("junit:junit:4.13.2")
}
