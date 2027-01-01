import java.util.Properties

// Version code = number of commits on HEAD, so a build of a later commit always installs over an
// earlier one, on the Mac and in GitHub Actions alike (the in-app updater compares it).
// `-PluxeVersionCode=N` overrides it.
val luxeVersionCode: Int = (findProperty("luxeVersionCode") as String?)?.toIntOrNull()
    ?: runCatching {
        providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
            .standardOutput.asText.get().trim().toInt()
    }.getOrDefault(1)

// What people read: 0.2.0 is commit 114, 0.2.1 the next one. A new line of versions changes both.
val versionLine = "0.2"
val versionLineStart = 114
val luxeVersionName = if (luxeVersionCode >= versionLineStart) "$versionLine.${luxeVersionCode - versionLineStart}" else "0.1.$luxeVersionCode"

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.luxe.companion"
    compileSdk = 36

    // The metal grain (art/blast.png) is the web app's: one copy for both.
    sourceSets["main"].assets.srcDir("../web/public")
    // So are the glazes of the pottery cups.
    sourceSets["main"].assets.srcDir("../web/src/cupskins")
    // "What's new" in Settings shows the notes written for GitHub (data/ReleaseNotes.kt).
    sourceSets["main"].assets.srcDir("../docs/releases")

    defaultConfig {
        applicationId = "com.luxe.companion"
        minSdk = 29
        targetSdk = 35
        versionCode = luxeVersionCode
        versionName = luxeVersionName
        buildConfigField("String", "VERSION_LINE", "\"$versionLine\"")
        buildConfigField("int", "VERSION_LINE_START", "$versionLineStart")
        // Gemini key for puck check & shot reader, optional in local.properties (git-ignored): gemini.key=...
        val local = Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
        }
        buildConfigField("String", "GEMINI_KEY", "\"${local.getProperty("gemini.key", "").trim()}\"")
        // In-app updater: GitHub Releases of this repo (anonymous on public repos; optional github.token for private repos).
        buildConfigField("String", "UPDATE_REPO", "\"${local.getProperty("github.repo", "davidmarinangeli/Luxe").trim()}\"")
        buildConfigField("String", "UPDATE_TOKEN", "\"${local.getProperty("github.token", "").trim()}\"")
        // -Ptwin: a separate "Luxe test" app (com.luxe.companion.test) for a build signed with another
        // debug key (a cloud build): it installs next to the dock's app and leaves it and its data alone.
        if (project.hasProperty("twin")) {
            applicationIdSuffix = ".test"
            manifestPlaceholders["appLabel"] = "Luxe test"
        } else {
            manifestPlaceholders["appLabel"] = "@string/app_name"
        }
    }

    // -Pluxe.keystore=/path/to/debug.keystore signs with that file (CI: the Mac's debug keystore from the
    // DEBUG_KEYSTORE secret). Named explicitly because AGP's default debug keystore location depends on
    // the environment: a CI build that silently got a fresh key could not update the dock's app.
    val dockKeystore = (project.findProperty("luxe.keystore") as String?)?.let { file(it) }
    if (dockKeystore != null) {
        check(dockKeystore.isFile) { "luxe.keystore: $dockKeystore does not exist" }
        signingConfigs.create("dock") {
            storeFile = dockKeystore
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            // Sideloaded personal app: sign with the debug key so the release build installs
            // over the debug one and keeps its data. R8 matters on the old Snapdragon 625.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("dock") ?: signingConfigs.getByName("debug")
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
    testOptions {
        // Robolectric screenshot tests (SetupScreenShots) need the app's resources and fonts.
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // -Pwebdata rewrites web/src/gen/machine.json (WebDataExport) instead of checking it.
            if (project.hasProperty("webdata")) {
                test.systemProperty("luxe.webdata", "1")
                test.outputs.upToDateWhen { false }
            }
            project.findProperty("relay")?.let {
                test.systemProperty("luxe.relay", it.toString())
                test.systemProperty("luxe.relay.dir", project.property("relayDir").toString())
            }
            // -Pfilm: the cups' way there and back, picture by picture (CupTravel).
            if (project.hasProperty("film")) {
                test.systemProperty("luxe.film", layout.buildDirectory.dir("shots").get().asFile.path)
                test.outputs.upToDateWhen { false }
            }
            if (project.hasProperty("shots")) {
                test.maxParallelForks = 2
                test.systemProperty("luxe.shots", layout.buildDirectory.dir("shots").get().asFile.path)
                // -Pscreens=beans,care renders only those screens of AllScreensShots.
                project.findProperty("screens")?.let { test.systemProperty("luxe.screens", it.toString()) }
                // -Pcup=drip serves every drink in that cup.
                project.findProperty("cup")?.let { test.systemProperty("luxe.cup", it.toString()) }
                project.findProperty("lang")?.let { test.systemProperty("luxe.lang", it.toString()) }
                if (project.hasProperty("light")) test.systemProperty("luxe.light", "1")
                test.outputs.upToDateWhen { false }
            }
        }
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
    // Screenshot tests on the JVM: ./gradlew testDebugUnitTest -Pshots → app/build/shots/*.png
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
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
