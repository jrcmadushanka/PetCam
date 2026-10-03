package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import com.civdevops.petcam.core.model.PetSoundId
import com.civdevops.petcam.core.model.SoundPackId
import com.civdevops.petcam.core.model.audio.*
import com.civdevops.petcam.core.model.camera.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CameraAdaptiveOverlayTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun captureSlotAndSoundStripNeverMoveAcrossModesAndRecordingStates() {
        val state = mutableStateOf(ready())
        rule.setContent {
            PetCamTheme {
                Box(Modifier.size(360.dp, 640.dp)) { Screen(state.value) }
            }
        }
        val captureBounds = rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot
        val stripBounds = rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot
        for (recording in listOf(RecordingState.Idle, RecordingState.Preparing, RecordingState.Recording(1_000), RecordingState.Paused(1_000), RecordingState.Finalizing)) {
            rule.runOnIdle { state.value = ready().copy(captureMode = CaptureMode.VIDEO, recordingState = recording) }
            rule.waitForIdle()
            assertEquals(captureBounds, rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot)
            assertEquals(stripBounds, rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot)
        }
        rule.runOnIdle { state.value = ready() }
        rule.waitForIdle()
        assertEquals(captureBounds, rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun handleCollapsesSpineWithoutMovingSoundStripOrCapture() {
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready()) } } }
        val strip = rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot
        rule.onNodeWithTag(CATEGORY_HANDLE_TAG).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(SOUND_SPINE_TAG).assertDoesNotExist()
        rule.onNodeWithTag(CATEGORY_BUTTON_TAG).assertIsDisplayed()
        assertEquals(strip, rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot)
        rule.onNodeWithTag(CATEGORY_HANDLE_TAG).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(SOUND_SPINE_TAG).assertIsDisplayed()
    }

    @Test
    fun initialCompositionDoesNotDispatchSelectionOrShowSelectionLine() {
        val actions = mutableListOf<CameraAction>()
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready(), actions::add) } } }
        rule.waitForIdle()
        assertTrue(actions.isEmpty())
        rule.onNodeWithTag(SOUND_SELECTION_LINE_TAG).assertDoesNotExist()
    }

    @Test
    fun scrollingSettlesOnceAndLeavesNoSelectionLine() {
        val actions = mutableListOf<CameraAction>()
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready(), actions::add) } } }
        rule.onNodeWithTag(SOUND_SPINE_TAG).performTouchInput { swipeUp(durationMillis = 500) }
        rule.waitForIdle()
        assertEquals(1, actions.count { it == CameraAction.AttentionSoundScrollStarted })
        assertEquals(1, actions.count { it is CameraAction.AttentionSoundSelectionSettled })
        rule.onNodeWithTag(SOUND_SELECTION_LINE_TAG).assertDoesNotExist()
    }

    @Test
    fun landscapeModeSelectorIsAboveFlashAndTimerIsAtTop() {
        rule.setContent {
            PetCamTheme {
                Box(Modifier.requiredSize(640.dp, 360.dp)) {
                    Screen(ready().copy(captureMode = CaptureMode.VIDEO, recordingState = RecordingState.Recording(5_000)))
                }
            }
        }
        val mode = rule.onNodeWithText("Video").fetchSemanticsNode().boundsInRoot
        val flash = rule.onNodeWithTag(FLASH_CONTROL_TEST_TAG).fetchSemanticsNode().boundsInRoot
        val timer = rule.onNodeWithTag("camera_recording_timer").fetchSemanticsNode().boundsInRoot
        val capture = rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(mode.bottom <= flash.top)
        assertTrue(timer.bottom < capture.top)
        rule.onNodeWithTag(ATTENTION_SOUND_SUPPORTING_PANE_TEST_TAG).assertDoesNotExist()
    }

    @androidx.compose.runtime.Composable
    private fun Screen(state: CameraUiState, action: (CameraAction) -> Unit = {}) {
        CameraPreviewScreenContent(
            CameraPreviewStatus.READY, state, CameraLayoutMode.COMPACT,
            action, {}, {}, {}, canCapturePhoto = true,
            onRequestCapturePermission = {}, onOpenSettings = {}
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
                CameraLens.BACK, FlashMode.OFF, VideoQuality.HD
            ),
            attentionSound = AttentionSoundUiState(
                listOf(PetSoundCategories.Dogs), PetSoundCategories.Dogs, sounds, sounds.first().id
            )
        )
    }
}
