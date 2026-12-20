import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Signing release: dibaca dari environment (GitHub Secrets) atau keystore.properties (lokal).
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(propName)

val releaseStoreFile: String? = signingValue("SIGNING_STORE_FILE", "storeFile")

android {
    namespace = "com.liteplayer.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.liteplayer.app"
        minSdk = 26
        targetSdk = 35
        // Versi diisi dari tag rilis (mis. v1.2.0) lewat APP_VERSION_NAME. versionCode = major*10000 + minor*100 + patch,
        // sehingga versi yang lebih baru selalu bisa menimpa yang lama.
        val verName = System.getenv("APP_VERSION_NAME")?.removePrefix("v")?.takeIf { it.isNotBlank() } ?: "1.0.0"
        val verParts = verName.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        versionCode = verParts.getOrElse(0) { 0 } * 10000 + verParts.getOrElse(1) { 0 } * 100 + verParts.getOrElse(2) { 0 }
        versionName = verName
        resourceConfigurations += listOf("en", "id")
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        if (releaseStoreFile != null && file(releaseStoreFile).exists()) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = signingValue("SIGNING_STORE_PASSWORD", "storePassword")
                keyAlias = signingValue("SIGNING_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("SIGNING_KEY_PASSWORD", "keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += "-opt-in=androidx.media3.common.util.UnstableApi"
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui)
    // Dekoder FFmpeg (software) untuk video yang tidak didukung dekoder bawaan HP, mis. H.264 10-bit. Lisensi GPL-3.0.
    implementation(libs.androidx.nextlib.media3ext)
    // Encoder MP3 (LAME). Pustaka lama ini membawa com.android.support yang bentrok dengan AndroidX.
    implementation("com.github.naman14:TAndroidLame:1.1") {
        exclude(group = "com.android.support")
    }

    implementation(libs.androidx.datastore.preferences)
}
