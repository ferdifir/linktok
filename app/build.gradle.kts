import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.ferdifir.linktok"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ferdifir.linktok"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "0.2.6"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = if (keystorePropertiesFile.exists()) {
                signingConfigs.getByName("release")
            } else {
                logger.warn("keystore.properties tidak ditemukan; release memakai debug signing")
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    // WebView compat: document-start script untuk jembatan TTS (pengganti
    // speechSynthesis yang tidak tersedia di Android WebView).
    implementation("androidx.webkit:webkit:1.18.0")

    // Material 3: kartu, tombol ber-hierarki, switch, slider, text field.
    // Tema di values/themes.xml mengikuti palet gelap aplikasi.
    implementation("androidx.viewpager:viewpager:1.0.0")
    implementation("com.google.android.material:material:1.12.0")

    // Sora Editor (LGPL-2.1) untuk editor kode scene; Monarch untuk pewarnaan
    // sintaks HTML/CSS/JS dan bahasa pendukung tanpa mesin editor buatan sendiri.
    implementation("io.github.rosemoe:editor:0.24.6")
    implementation("io.github.rosemoe:language-monarch:0.24.6")
    implementation("io.github.dingyi222666.monarch:monarch-language-pack:1.0.2")

    // Library engine internal (binary, tidak ikut repo publik).
    implementation(files("libs/engine.aar"))
}
