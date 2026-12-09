package com.civdevops.petcam

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.civdevops.petcam.camera.CameraPreviewHost
import com.civdevops.petcam.data.camera.CameraXSession
import com.civdevops.petcam.feature.gallery.GalleryRoute
import com.civdevops.petcam.feature.gallery.LatestMediaButton
import com.civdevops.petcam.feature.settings.SettingsRoute

// Interim root switch; replaced by typed Navigation 3 keys in Phase 10.
private enum class AppScreen {
    CAMERA,
    SETTINGS,
    GALLERY,
}

@Composable
fun PetCamRoot(cameraXSession: CameraXSession) {
    var screen by rememberSaveable { mutableStateOf(AppScreen.CAMERA) }

    BackHandler(enabled = screen != AppScreen.CAMERA) {
        screen = AppScreen.CAMERA
    }

    when (screen) {
        AppScreen.CAMERA -> CameraPreviewHost(
            cameraXSession = cameraXSession,
            onOpenSettings = { screen = AppScreen.SETTINGS },
            latestMediaContent = { LatestMediaButton(onOpenGallery = { screen = AppScreen.GALLERY }) },
        )

        AppScreen.SETTINGS -> SettingsRoute()

        AppScreen.GALLERY -> GalleryRoute(
            onBack = { screen = AppScreen.CAMERA },
            onOpenMedia = { /* Media viewer arrives in Phase 9. */ },
        )
    }
}
