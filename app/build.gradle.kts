plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.outdoor.timer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.outdoor.timer"
        minSdk = 26
        targetSdk = 33
        versionCode = 2
        versionName = "1.0.1"
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.04.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    // Jetpack WindowManager - foldable posture & hinge-safe layout (Google guidance)
    implementation("androidx.window:window:1.5.0")
    implementation("androidx.window:window-core:1.5.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")

    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    // GitHub: Kyant0/AndroidLiquidGlass — real AGSL refraction + interactive glass
    implementation("io.github.kyant0:backdrop:1.0.6")
    // GitHub: Kyant0/Capsule — G2 continuous-curvature corners
    implementation("io.github.kyant0:capsule:2.1.3")
    // GitHub: feice11/mochi-compose — iOS-style glass group (metaball merge) + components
    implementation("io.github.feice11:mochi-compose:0.3.0")
}
