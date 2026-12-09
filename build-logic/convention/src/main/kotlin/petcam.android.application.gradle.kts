plugins {
    id("com.android.application")
}

android {
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // 24: required by Navigation 3 (Android 7.0+).
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}