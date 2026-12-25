plugins {
    id("com.android.application")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

android {
    namespace = "app.aaral.vault"
    compileSdk = flutter.compileSdkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "app.aaral.vault"
        minSdk = 26
        targetSdk = flutter.targetSdkVersion
        // Keep in sync with pubspec.yaml version (0.6.6+18). Set explicitly so
        // direct Gradle builds (without the Flutter tool) also stamp it right.
        versionCode = 18
        versionName = "0.6.6"
    }

    // TDLib (optional Telegram backup): Java API jar + libtdjni.so are
    // built from the pinned tdlib/td commit (ba53e6a, TDLib 1.8.72,
    // same pin as TeleVault) into tdlib-out/ at the repo root.
    // tdlib-out/ is gitignored — binaries are never committed; see
    // README "Telegram backup" for how to rebuild them.
    sourceSets {
        getByName("main") {
            jniLibs.directories.add("../../tdlib-out/libs")
        }
    }

    signingConfigs {
        // Persistent test-signing key kept OUTSIDE the repo (and outside
        // the ephemeral ~/.android) so update installs keep working
        // across sandbox restarts. The original debug key was lost in a
        // restart before v0.3, which is why v0.3 cannot install over
        // v0.2.1. TODO: real release keystore before publishing.
        create("aaralTest") {
            val ks = listOf(
                file("/home/hatch/workspace/tools/aaral-signing/debug.keystore"),
                file(System.getProperty("user.home") +
                    "/workspace/tools/aaral-signing/debug.keystore")
            ).firstOrNull { it.exists() } ?: file("missing.keystore")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (signingConfigs.getByName("aaralTest").storeFile != null) {
                signingConfigs.getByName("aaralTest")
            } else {
                signingConfigs.getByName("debug")
            }
            // Minify/shrink on by default. The Muse sandbox cannot run
            // Gradle worker daemons (localhost sockets), which javac and
            // R8 need, so sandbox builds pass -PnoMinify and exclude
            // compileReleaseJavaWithJavac (registrant pre-compiled by hand).
            val noMinify = project.hasProperty("noMinify")
            isMinifyEnabled = !noMinify
            isShrinkResources = !noMinify
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    // Fingerprint unlock (BiometricPrompt) and FileProvider for sharing.
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.core:core-ktx:1.13.1")
    // Google Identity AuthorizationClient for optional Drive sync
    // (drive.appdata scope only; see DriveConfig).
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    testImplementation("junit:junit:4.13.2")
    // TDLib Java API (org.drinkless.tdlib), built with libtdjni.so.
    implementation(files("../../tdlib-out/tdlib.jar"))
}

flutter {
    source = "../.."
}
