package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import com.civdevops.petcam.core.model.PetSoundId
import com.civdevops.petcam.core.model.SoundPackId
import com.civdevops.petcam.core.model.audio.PetSound
import com.civdevops.petcam.core.model.audio.PetSoundCategories
import com.civdevops.petcam.core.model.audio.PetSoundSource
import com.civdevops.petcam.core.model.camera.CameraCapabilities
import com.civdevops.petcam.core.model.camera.CameraLens
import com.civdevops.petcam.core.model.camera.CameraLensCapabilities
import com.civdevops.petcam.core.model.camera.CaptureMode
import com.civdevops.petcam.core.model.camera.FlashMode
import com.civdevops.petcam.core.model.camera.RecordingState
import com.civdevops.petcam.core.model.camera.VideoQuality
import org.junit.Rule
import org.junit.Test

/**
 * Runs the Accessibility Test Framework (touch targets, labels, contrast, duplicate
 * descriptions) over each camera layout and recording state.
 */
class CameraAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    private fun check(width: Dp, height: Dp, state: CameraUiState) {
        rule.enableAccessibilityChecks()
        rule.setContent { PetCamTheme { Box(Modifier.requiredSize(width, height)) { Screen(state) } } }
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun portraitPhoto() = check(412.dp, 892.dp, ready())

    @Test
    fun portraitRecording() =
        check(412.dp, 892.dp, ready().copy(captureMode = CaptureMode.VIDEO, recordingState = RecordingState.Recording(3_000)))

    @Test
    fun landscapePhoto() = check(892.dp, 412.dp, ready())

    @Test
    fun landscapePaused() =
        check(892.dp, 412.dp, ready().copy(captureMode = CaptureMode.VIDEO, recordingState = RecordingState.Paused(3_000)))

    @Composable
    private fun Screen(state: CameraUiState) {
        CameraPreviewScreenContent(
            CameraPreviewStatus.READY,
            state,
            {},
            {},
            {},
            {},
            canCapturePhoto = true,
            onRequestCapturePermission = {},
            onOpenSettings = {},
        )
    }

    private fun ready(): CameraUiState {
        val sounds = (1..3).map {
            PetSound(PetSoundId("dog:$it"), SoundPackId("starter"), PetSoundCategories.Dogs, "Dog $it", PetSoundSource.Bundled)
        }
        val lens = CameraLensCapabilities(true, setOf(VideoQuality.HD))
        return CameraUiState(
            configuration = CameraConfigurationState.Ready(
                CameraCapabilities(mapOf(CameraLens.BACK to lens, CameraLens.FRONT to lens)),
                CameraLens.BACK,
                FlashMode.OFF,
                VideoQuality.HD,
            ),
            attentionSound = AttentionSoundUiState(
                listOf(PetSoundCategories.Dogs),
                PetSoundCategories.Dogs,
                sounds,
                sounds.first().id,
            ),
        )
    }
}
