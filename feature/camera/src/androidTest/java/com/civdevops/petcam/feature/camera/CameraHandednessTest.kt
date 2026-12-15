package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import com.civdevops.petcam.core.model.camera.CameraCapabilities
import com.civdevops.petcam.core.model.camera.CameraLens
import com.civdevops.petcam.core.model.camera.CameraLensCapabilities
import com.civdevops.petcam.core.model.camera.FlashMode
import com.civdevops.petcam.core.model.camera.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The public camera screen maps the left-handed setting to a physical screen edge. */
class CameraHandednessTest {
    @get:Rule
    val rule = createComposeRule()

    private fun railEdge(leftHanded: Boolean, direction: LayoutDirection): String {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                PetCamTheme {
                    Box(Modifier.requiredSize(900.dp, 480.dp).consumeWindowInsets(WindowInsets.safeDrawing)) {
                        CameraPreviewScreen(
                            previewStatus = CameraPreviewStatus.READY,
                            uiState = ready().copy(leftHandedControls = leftHanded),
                            onAction = {},
                            onRequestCameraPermission = {},
                            onRetry = {},
                            previewContent = {},
                            modifier = Modifier.fillMaxSize(),
                            canCapturePhoto = true,
                            onRequestCapturePermission = {},
                            onOpenSettings = {},
                        )
                    }
                }
            }
        }
        val surface = rule.onNodeWithTag(CAMERA_SURFACE_TAG).fetchSemanticsNode().boundsInRoot
        val rail = rule.onNodeWithTag(LANDSCAPE_ACTION_RAIL_TAG).fetchSemanticsNode().boundsInRoot
        return if (rail.center.x < surface.center.x) "left" else "right"
    }

    @Test
    fun rightHandedLtrPutsRailOnTheRight() = assertEquals("right", railEdge(false, LayoutDirection.Ltr))

    @Test
    fun leftHandedLtrPutsRailOnTheLeft() = assertEquals("left", railEdge(true, LayoutDirection.Ltr))

    @Test
    fun rightHandedRtlStillPutsRailOnTheRight() = assertEquals("right", railEdge(false, LayoutDirection.Rtl))

    @Test
    fun leftHandedRtlPutsRailOnTheLeft() = assertEquals("left", railEdge(true, LayoutDirection.Rtl))

    private fun ready(): CameraUiState {
        val lens = CameraLensCapabilities(true, setOf(VideoQuality.HD))
        return CameraUiState(
            configuration = CameraConfigurationState.Ready(
                CameraCapabilities(mapOf(CameraLens.BACK to lens, CameraLens.FRONT to lens)),
                CameraLens.BACK,
                FlashMode.OFF,
                VideoQuality.HD,
            ),
        )
    }
}
