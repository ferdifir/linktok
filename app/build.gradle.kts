plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ferdifir.linktok"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ferdifir.linktok"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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
    implementation("com.google.android.material:material:1.12.0")

    // Sora Editor (LGPL-2.1) untuk editor kode scene; Monarch untuk pewarnaan
    // sintaks HTML/CSS/JS dan bahasa pendukung tanpa mesin editor buatan sendiri.
    implementation("io.github.rosemoe:editor:0.24.6")
    implementation("io.github.rosemoe:language-monarch:0.24.6")
    implementation("io.github.dingyi222666.monarch:monarch-language-pack:1.0.2")

    // "Otak" Go (gomobile). Dibuat oleh scripts/build-engine.sh — jalankan dulu
    // sebelum `./gradlew assembleDebug`.
    implementation(files("libs/engine.aar"))
}
