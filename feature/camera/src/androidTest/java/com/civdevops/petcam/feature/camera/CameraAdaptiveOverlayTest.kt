package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CameraAdaptiveOverlayTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun captureSlotAndSoundStripNeverMoveAcrossModesAndRecordingStates() {
        val state = mutableStateOf(ready())
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(state.value) } } }
        val captureBounds = rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot
        val stripBounds = rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot
        for (recording in listOf(
            RecordingState.Idle,
            RecordingState.Preparing,
            RecordingState.Recording(1_000),
            RecordingState.Paused(1_000),
            RecordingState.Finalizing
        )) {
            rule.runOnIdle { state.value = ready().copy(captureMode = CaptureMode.VIDEO, recordingState = recording) }
            rule.waitForIdle()
            assertEquals(captureBounds, rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot)
            assertEquals(stripBounds, rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot)
        }
    }

    @Test
    fun portraitHandleCollapsesSpineWithoutMovingSoundStripOrCapture() {
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready()) } } }
        val strip = rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot
        val capture = rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot
        rule.onNodeWithTag(CATEGORY_HANDLE_TAG).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(SOUND_SPINE_TAG).assertDoesNotExist()
        rule.onNodeWithTag(CATEGORY_BUTTON_TAG).assertIsDisplayed()
        assertEquals(strip, rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot)
        assertEquals(capture, rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot)
        rule.onNodeWithTag(CATEGORY_HANDLE_TAG).performClick()
        rule.waitForIdle()
        rule.onNodeWithTag(SOUND_SPINE_TAG).assertIsDisplayed()
    }

    @Test
    fun initialCompositionDoesNotDispatchSoundSelection() {
        val actions = mutableListOf<CameraAction>()
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready(), actions::add) } } }
        rule.waitForIdle()
        assertTrue(actions.isEmpty())
    }

    @Test
    fun portraitSpineScrollSettlesExactlyOnce() {
        val actions = mutableListOf<CameraAction>()
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready(), actions::add) } } }
        rule.onNodeWithTag(SOUND_SPINE_TAG).performTouchInput { swipeUp(durationMillis = 500) }
        rule.waitForIdle()
        assertEquals(1, actions.count { it == CameraAction.AttentionSoundScrollStarted })
        assertEquals(1, actions.count { it is CameraAction.AttentionSoundSelectionSettled })
    }

    @Test
    fun landscapeTrayScrollSettlesExactlyOnce() {
        val actions = mutableListOf<CameraAction>()
        rule.setContent {
            PetCamTheme { Box(Modifier.requiredSize(640.dp, 360.dp)) { Screen(ready(), actions::add) } }
        }
        rule.onNodeWithTag(SOUND_TRAY_TAG).performTouchInput { swipeLeft(durationMillis = 500) }
        rule.waitForIdle()
        assertEquals(1, actions.count { it == CameraAction.AttentionSoundScrollStarted })
        assertEquals(1, actions.count { it is CameraAction.AttentionSoundSelectionSettled })
    }

    @Test
    fun portraitUsesHorizontalSegmentedModesBelowSoundStrip() {
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready()) } } }
        val photo = rule.onNodeWithTag(PHOTO_MODE_TEST_TAG).fetchSemanticsNode().boundsInRoot
        val video = rule.onNodeWithTag(VIDEO_MODE_TEST_TAG).fetchSemanticsNode().boundsInRoot
        val sound = rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot
        val capture = rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot
        assertEquals(photo.center.y, video.center.y, 0.5f)
        assertTrue(photo.center.x < video.center.x)
        // Segmented buttons share (overlap) one border; anything more means they are not a row.
        val sharedBorder = with(rule.density) { SegmentedButtonDefaults.BorderWidth.toPx() }
        assertTrue(photo.right - video.left <= sharedBorder + 0.5f)
        assertTrue(sound.bottom <= photo.top)
        assertTrue(video.bottom <= capture.top)
        rule.onNodeWithTag(SOUND_TRAY_TAG).assertDoesNotExist()
    }

    @Test
    fun portraitCaptureIsCentredWithSymmetricFlashAndLens() {
        val state = mutableStateOf(ready())
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(state.value) } } }
        fun assertRow() {
            val surface = rule.onNodeWithTag(CAMERA_SURFACE_TAG).fetchSemanticsNode().boundsInRoot
            val capture = rule.onNodeWithTag(CAPTURE_SLOT_TAG).fetchSemanticsNode().boundsInRoot
            val flash = rule.onNodeWithTag(FLASH_CONTROL_TEST_TAG).fetchSemanticsNode().boundsInRoot
            val lens = rule.onNodeWithTag(LENS_CONTROL_TEST_TAG).fetchSemanticsNode().boundsInRoot
            assertEquals(surface.center.x, capture.center.x, 0.5f)
            assertEquals(capture.center.x - flash.center.x, lens.center.x - capture.center.x, 0.5f)
            assertEquals(capture.center.y, flash.center.y, 0.5f)
            assertEquals(capture.center.y, lens.center.y, 0.5f)
        }
        assertRow()
        rule.runOnIdle {
            state.value = ready().copy(captureMode = CaptureMode.VIDEO, recordingState = RecordingState.Recording(1_000))
        }
        rule.waitForIdle()
        assertRow()
    }

    @Test
    fun portraitSpineIsOnTheRightWithCategorySelectorOutsideTheWheel() {
        rule.setContent { PetCamTheme { Box(Modifier.size(360.dp, 640.dp)) { Screen(ready()) } } }
        val spine = rule.onNodeWithTag(SOUND_SPINE_TAG).fetchSemanticsNode().boundsInRoot
        val handle = rule.onNodeWithTag(CATEGORY_HANDLE_TAG).fetchSemanticsNode().boundsInRoot
        val category = rule.onNodeWithTag(CATEGORY_BUTTON_TAG).fetchSemanticsNode().boundsInRoot
        val strip = rule.onNodeWithTag(SOUND_STRIP_TAG).fetchSemanticsNode().boundsInRoot
        val video = rule.onNodeWithTag(VIDEO_MODE_TEST_TAG).fetchSemanticsNode().boundsInRoot
        val lens = rule.onNodeWithTag(LENS_CONTROL_TEST_TAG).fetchSemanticsNode().boundsInRoot
        assertTrue(spine.height > spine.width)
        assertTrue(strip.right <= spine.left)
        assertTrue(video.right <= spine.left)
        assertTrue(lens.right <= category.left + 0.5f)
        assertTrue(spine.bottom <= handle.top)
        assertTrue(handle.bottom <= category.top)
    }

    @Test
    fun landscapeRailControlsShareOneCentrelineWithEqualPrimaryGaps() {
        rule.setContent { PetCamTheme { Box(Modifier.requiredSize(900.dp, 480.dp)) { Screen(ready()) } } }
        val surface = node(CAMERA_SURFACE_TAG)
        val rail = node(LANDSCAPE_ACTION_RAIL_TAG)
        val photo = node(PHOTO_MODE_TEST_TAG)
        val video = node(VIDEO_MODE_TEST_TAG)
        val flash = node(FLASH_CONTROL_TEST_TAG)
        val capture = node(CAPTURE_SLOT_TAG)
        val lens = node(LENS_CONTROL_TEST_TAG)
        val gap = px(LandscapeOverlayMetrics.railGap)
        assertEquals(px(LandscapeOverlayMetrics.railWidth), rail.width, 0.5f)
        assertEquals(surface.right, rail.right, 0.5f)
        for (control in listOf(photo, video, flash, capture, lens)) {
            assertEquals(rail.center.x, control.center.x, 0.5f)
        }
        // Layout snaps to whole pixels, so allow one physical pixel of rounding per gap.
        assertEquals(gap, video.top - photo.bottom, 1f)
        assertEquals(gap, capture.top - flash.bottom, 1f)
        assertEquals(gap, lens.top - capture.bottom, 1f)
        assertTrue(video.bottom < flash.top)
    }

    @Test
    fun shortLandscapeWindowUsesSingleModeToggleWithoutOverlap() {
        val actions = mutableListOf<CameraAction>()
        rule.setContent {
            PetCamTheme { Box(Modifier.requiredSize(720.dp, 320.dp)) { Screen(ready(), actions::add) } }
        }
        rule.onNodeWithTag(PHOTO_MODE_TEST_TAG).assertDoesNotExist()
        val toggle = node(MODE_TOGGLE_TEST_TAG)
        val flash = node(FLASH_CONTROL_TEST_TAG)
        val capture = node(CAPTURE_SLOT_TAG)
        val lens = node(LENS_CONTROL_TEST_TAG)
        assertTrue(toggle.bottom <= flash.top)
        assertTrue(lens.bottom <= node(CAMERA_SURFACE_TAG).bottom)
        for (control in listOf(flash, capture, lens)) assertEquals(toggle.center.x, control.center.x, 0.5f)
        rule.onNodeWithTag(MODE_TOGGLE_TEST_TAG).performClick()
        assertEquals(listOf<CameraAction>(CameraAction.SetCaptureMode(CaptureMode.VIDEO)), actions)
    }

    @Test
    fun landscapeCaptureSlotNeverMovesAcrossModesAndRecordingStates() {
        val state = mutableStateOf(ready())
        rule.setContent { PetCamTheme { Box(Modifier.requiredSize(800.dp, 400.dp)) { Screen(state.value) } } }
        val captureBounds = node(CAPTURE_SLOT_TAG)
        val flashBounds = node(FLASH_CONTROL_TEST_TAG)
        val lensBounds = node(LENS_CONTROL_TEST_TAG)
        for (recording in listOf(
            RecordingState.Idle,
            RecordingState.Preparing,
            RecordingState.Recording(1_000),
            RecordingState.Paused(1_000),
            RecordingState.Finalizing
        )) {
            rule.runOnIdle { state.value = ready().copy(captureMode = CaptureMode.VIDEO, recordingState = recording) }
            rule.waitForIdle()
            assertEquals(captureBounds, node(CAPTURE_SLOT_TAG))
            assertEquals(flashBounds, node(FLASH_CONTROL_TEST_TAG))
            assertEquals(lensBounds, node(LENS_CONTROL_TEST_TAG))
        }
    }

    @Test
    fun landscapePauseAndStopFormOneAttachedVerticalGroup() {
        rule.setContent {
            PetCamTheme {
                Box(Modifier.requiredSize(800.dp, 400.dp)) {
                    Screen(ready().copy(captureMode = CaptureMode.VIDEO, recordingState = RecordingState.Recording(5_000)))
                }
            }
        }
        val pause = rule.onNodeWithContentDescription(context.getString(R.string.camera_pause_recording))
            .assertHasClickAction().fetchSemanticsNode().boundsInRoot
        val stop = rule.onNodeWithContentDescription(context.getString(R.string.camera_stop_recording))
            .assertHasClickAction().fetchSemanticsNode().boundsInRoot
        val group = node(RECORDING_CONTROL_GROUP_TAG)
        val capture = node(CAPTURE_SLOT_TAG)
        assertEquals(pause.center.x, stop.center.x, 0.5f)
        assertEquals(pause.bottom, stop.top, 0.5f)
        assertTrue(pause.height >= px(48.dp) - 0.5f && stop.height >= px(48.dp) - 0.5f)
        assertTrue(group.top >= capture.top - 0.5f && group.bottom <= capture.bottom + 0.5f)
        val timer = node(RECORDING_TIMER_TAG)
        assertTrue(timer.bottom < capture.top)
    }

    @Test
    fun landscapeTrayShowsTinyNamesAndKeepsThumbnailBesideSelectedSound() {
        rule.setContent { PetCamTheme { Box(Modifier.requiredSize(800.dp, 400.dp)) { Screen(ready()) } } }
        rule.onAllNodesWithText("Dog 2", useUnmergedTree = true).onFirst().assertExists()
        rule.onNodeWithTag(SOUND_SPINE_TAG).assertDoesNotExist()
        val thumbnail = node(LATEST_MEDIA_TAG)
        val strip = node(SOUND_STRIP_TAG)
        val tray = node(SOUND_TRAY_TAG)
        val category = node(CATEGORY_BUTTON_TAG)
        val settings = node(SETTINGS_CONTROL_TEST_TAG)
        val rail = node(LANDSCAPE_ACTION_RAIL_TAG)
        assertEquals(px(LandscapeOverlayMetrics.railGap), strip.left - thumbnail.right, 0.5f)
        assertEquals(thumbnail.center.y, strip.center.y, 0.5f)
        assertTrue(strip.right <= tray.left)
        assertTrue(tray.right <= category.left)
        assertTrue(category.right <= rail.left + 0.5f)
        assertTrue(settings.right < rail.left && settings.bottom < strip.top)
    }

    @Test
    fun landscapeControlSideStartMirrorsRailAndUtilityCluster() {
        rule.setContent {
            PetCamTheme {
                Box(Modifier.requiredSize(800.dp, 400.dp)) { Screen(ready(), side = CameraControlSide.Start) }
            }
        }
        val surface = node(CAMERA_SURFACE_TAG)
        val rail = node(LANDSCAPE_ACTION_RAIL_TAG)
        val capture = node(CAPTURE_SLOT_TAG)
        val thumbnail = node(LATEST_MEDIA_TAG)
        val strip = node(SOUND_STRIP_TAG)
        val settings = node(SETTINGS_CONTROL_TEST_TAG)
        assertEquals(surface.left, rail.left, 0.5f)
        assertEquals(rail.center.x, capture.center.x, 0.5f)
        assertEquals(px(LandscapeOverlayMetrics.railGap), thumbnail.left - strip.right, 0.5f)
        assertTrue(thumbnail.right <= surface.right)
        assertTrue(settings.left > rail.right)
    }

    private fun node(tag: String) = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun px(dp: androidx.compose.ui.unit.Dp) = with(rule.density) { dp.toPx() }

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @androidx.compose.runtime.Composable
    private fun Screen(
        state: CameraUiState,
        action: (CameraAction) -> Unit = {},
        side: CameraControlSide = CameraControlSide.End
    ) {
        // Geometry tests must not depend on the emulator's status/navigation bar sizes.
        Box(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.safeDrawing)) {
            CameraPreviewScreenContent(
                CameraPreviewStatus.READY,
                state,
                action,
                {},
                {},
                {},
                canCapturePhoto = true,
                onRequestCapturePermission = {},
                onOpenSettings = {},
                landscapeControlSide = side
            )
        }
    }

    private fun ready(): CameraUiState {
        val sounds = (1..3).map {
            PetSound(
                PetSoundId("dog:$it"),
                SoundPackId("starter"),
                PetSoundCategories.Dogs,
                "Dog $it",
                PetSoundSource.Bundled
            )
        }
        val lens = CameraLensCapabilities(true, setOf(VideoQuality.HD))
        return CameraUiState(
            configuration = CameraConfigurationState.Ready(
                CameraCapabilities(mapOf(CameraLens.BACK to lens, CameraLens.FRONT to lens)),
                CameraLens.BACK,
                FlashMode.OFF,
                VideoQuality.HD
            ),
            attentionSound = AttentionSoundUiState(
                listOf(PetSoundCategories.Dogs),
                PetSoundCategories.Dogs,
                sounds,
                sounds.first().id
            )
        )
    }
}
