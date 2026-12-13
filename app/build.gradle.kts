// Build configuration of the Buscador Android app.

import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.octavio.buscador"
    // Compile against the newest APIs; behavior changes are opted into via targetSdk.
    compileSdk = 36

    defaultConfig {
        applicationId = "com.octavio.buscador"
        // Android 10+. LauncherApps and the APIs used here exist since long before that.
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    // Release signing. The key and its passwords live in `keystore.properties` at the project
    // root (git-ignored, never committed). That file contains:
    //   storeFile=/absolute/path/to/release.jks
    //   storePassword=...
    //   keyAlias=...
    //   keyPassword=...
    // Without it, `assembleRelease` still builds, but produces an unsigned APK.
    // Keep the keystore backed up: updates must be signed with the same key or Android refuses them.
    val keystoreFile = rootProject.file("keystore.properties")
    val releaseSigning = if (keystoreFile.exists()) {
        val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
        signingConfigs.create("release") {
            storeFile = file(props.getProperty("storeFile"))
            storePassword = props.getProperty("storePassword")
            keyAlias = props.getProperty("keyAlias")
            keyPassword = props.getProperty("keyPassword")
        }
    } else {
        null
    }

    buildTypes {
        release {
            signingConfig = releaseSigning
            // R8 strips unused code and resources (mostly from Compose): ~20 MB → a few MB.
            // No custom rules are needed: the app uses no reflection or serialization.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    // Java 17 bytecode. Build with a full JDK 17-21 (Gradle 8.14 cannot run on Java 25).
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // The Compose BOM pins mutually compatible versions of every Compose library.
    val composeBom = platform("androidx.compose:compose-bom:2025.10.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    // setContent, BackHandler and edge-to-edge support for ComponentActivity.
    implementation("androidx.activity:activity-compose:1.11.0")
    // collectAsStateWithLifecycle: stops collecting the app list while the screen is hidden.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")

    // Plain JVM unit tests for the pure search and favorites logic.
    testImplementation("junit:junit:4.13.2")
}
