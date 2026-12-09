plugins {
    id("petcam.android.library")
    id("petcam.android.compose")
}

android {
    namespace = "com.civdevops.petcam.core.ui"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)

    testImplementation(libs.junit)
}
