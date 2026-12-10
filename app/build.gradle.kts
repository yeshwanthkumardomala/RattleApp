import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.dyk.rattle"
    compileSdk = 36
    buildToolsVersion = "36.1.0"

    defaultConfig {
        // Same app id and signing key as v2.7.x, so this installs over it.
        applicationId = "com.dyk.rattle"
        minSdk = 26
        targetSdk = 36
        versionCode = 106
        versionName = "3.4.0"
        // phones are ARM; add x86_64 only for emulator test builds (./gradlew -Pemu ...)
        ndk { abiFilters += if (project.hasProperty("emu")) listOf("arm64-v8a", "armeabi-v7a", "x86_64") else listOf("arm64-v8a", "armeabi-v7a") }
    }
    androidResources { noCompress += "tflite" }

    signingConfigs {
        create("rattle") {
            // the one key all Rattle releases are signed with (see RESUME_NOTES.md); never change it
            storeFile = rootProject.file("../keys/rattle-dyk.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("rattle")
        }
        debug {
            signingConfig = signingConfigs.getByName("rattle")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs.useLegacyPackaging = true   // store native libs compressed: smaller download
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
    lint { abortOnError = false; checkReleaseBuilds = false }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("androidx.biometric:biometric:1.1.0")
    // receipt text: Google Play services' on-device recognizer (no native libs in our APK -> 16 KB-page safe)
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    // offline wake word ("Hey Jarvis" for now): openWakeWord models on LiteRT (16 KB-page ready)
    implementation("com.google.ai.edge.litert:litert:1.4.0")
}
