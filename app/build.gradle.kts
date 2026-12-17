plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.verzu.reality"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.verzu.reality"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    implementation("com.google.android.filament:filament-android:1.82.0")
    // The 1.82.0 runtime compiler is taken from the matching official release AAR.
    implementation(files("libs/filamat-v1.82.0-android.aar"))
    implementation("androidx.annotation:annotation:1.9.1")
    implementation("com.google.android.filament:filament-utils-android:1.82.0")
}
