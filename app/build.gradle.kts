import java.util.Properties

// Version code = number of commits on HEAD, so a build of a later commit always installs over an
// earlier one, on the Mac and in GitHub Actions alike (the in-app updater compares it).
// `-PluxeVersionCode=N` overrides it.
val luxeVersionCode: Int = (findProperty("luxeVersionCode") as String?)?.toIntOrNull()
    ?: runCatching {
        providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
            .standardOutput.asText.get().trim().toInt()
    }.getOrDefault(1)

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.luxe.companion"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.luxe.companion"
        // Built only for the Xiaomi Mi A2 Lite on Android 10.
        minSdk = 29
        targetSdk = 29
        versionCode = luxeVersionCode
        versionName = "0.1.$luxeVersionCode"
        // Gemini key for the puck verdict, from local.properties (git-ignored): gemini.key=...
        val local = Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        buildConfigField("String", "GEMINI_KEY", "\"${local.getProperty("gemini.key", "").trim()}\"")
        // In-app updater: GitHub Releases of this repo, read with a fine-grained token
        // (Contents: read-only on this repo only), from local.properties: github.token=...
        buildConfigField("String", "UPDATE_REPO", "\"${local.getProperty("github.repo", "davidmarinangeli/luxe").trim()}\"")
        buildConfigField("String", "UPDATE_TOKEN", "\"${local.getProperty("github.token", "").trim()}\"")
    }

    buildTypes {
        release {
            // Sideloaded personal app: sign with the debug key so the release build installs
            // over the debug one and keeps its data. R8 matters on the old Snapdragon 625.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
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
    lint {
        // Personal sideloaded app pinned to API 29 on purpose.
        disable += "ExpiredTargetSdkVersion"
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        freeCompilerArgs.add("-opt-in=androidx.compose.ui.text.ExperimentalTextApi")
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(platform("androidx.compose:compose-bom:2025.07.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    implementation("androidx.navigation:navigation-compose:2.9.3")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    // QR codes for the puck-photo upload page (pure Java, no camera code).
    implementation("com.google.zxing:core:3.5.3")
    ksp("androidx.room:room-compiler:2.7.2")
}
