plugins {
    id("petcam.kotlin.jvm")
}

dependencies {
    api(project(":core:model"))
    api(project(":domain"))
    implementation(libs.kotlinx.coroutines.test)
    implementation(libs.junit)
}
