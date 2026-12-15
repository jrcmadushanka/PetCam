plugins {
    id("petcam.android.application")
    id("petcam.android.compose")
    id("petcam.hilt")
    id("petcam.kotlin.serialization")
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.civdevops.petcam"

    defaultConfig {
        applicationId = "com.civdevops.petcam"
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // R8 code + resource shrinking for release (handoff app-size policy).
            optimization {
                enable = true
            }
        }
    }
}

// The Baseline Profile must be recorded on unobfuscated code. The baselineprofile plugin creates
// `nonMinifiedRelease` from `release` but doesn't switch off AGP 9's optimization block for it.
// finalizeDsl runs after the plugin's own setup, so this override wins.
androidComponents {
    finalizeDsl { android ->
        android.buildTypes.findByName("nonMinifiedRelease")?.optimization { enable = false }
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":data:settings"))
    implementation(project(":feature:settings"))
    implementation(project(":core:model"))
    implementation(project(":data:camera"))
    implementation(project(":data:media"))
    implementation(project(":feature:camera"))
    implementation(project(":feature:gallery"))
    implementation(project(":feature:mediaviewer"))
    implementation(project(":core:common"))
    implementation(project(":domain"))
    implementation(project(":data:audio"))
    implementation(project(":data:share"))

    implementation(libs.androidx.camera.viewfinder.compose)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":benchmark"))
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation3)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.androidx.compose.material.icons.extended)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.serialization.json)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}