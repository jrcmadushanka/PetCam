package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButton
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.designsystem.theme.CameraPreviewBackground
import com.civdevops.petcam.core.model.camera.CaptureMode
import com.civdevops.petcam.core.model.camera.RecordingState

internal const val CAPTURE_SLOT_TAG = "camera_capture_slot"
internal const val CAMERA_SURFACE_TAG = "camera_single_surface"
internal const val LANDSCAPE_ACTION_RAIL_TAG = "camera_landscape_action_rail"
internal const val LATEST_MEDIA_TAG = "camera_latest_media"

@Composable
fun CameraPreviewScreen(
    previewStatus: CameraPreviewStatus,
    uiState: CameraUiState,
    onAction: (CameraAction) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRetry: () -> Unit,
    previewContent: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    canCapturePhoto: Boolean,
    onRequestCapturePermission: () -> Unit,
    onOpenSettings: () -> Unit,
    latestMediaContent: @Composable () -> Unit = { LatestMediaPlaceholder() },
    onOpenAppSettings: () -> Unit = {},
) {
    CameraPreviewScreenContent(
        previewStatus, uiState, onAction,
        onRequestCameraPermission, onRetry, previewContent, modifier,
        canCapturePhoto, onRequestCapturePermission, onOpenSettings, latestMediaContent,
        landscapeControlSide = cameraControlSideFor(uiState.leftHandedControls, LocalLayoutDirection.current),
        onOpenAppSettings = onOpenAppSettings,
    )
}

/**
 * Handedness is about the physical edge of the screen, not reading direction: right-handed puts
 * the landscape rail on the right in both LTR and RTL locales.
 */
internal fun cameraControlSideFor(leftHanded: Boolean, layoutDirection: LayoutDirection): CameraControlSide {
    val startIsLeft = layoutDirection == LayoutDirection.Ltr
    return if (leftHanded == startIsLeft) CameraControlSide.Start else CameraControlSide.End
}

@Composable
internal fun CameraPreviewScreenContent(
    previewStatus: CameraPreviewStatus,
    uiState: CameraUiState,
    onAction: (CameraAction) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRetry: () -> Unit,
    previewContent: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    canCapturePhoto: Boolean,
    onRequestCapturePermission: () -> Unit,
    onOpenSettings: () -> Unit,
    latestMediaContent: @Composable () -> Unit = { LatestMediaPlaceholder() },
    landscapeControlSide: CameraControlSide = CameraControlSide.End,
    onOpenAppSettings: () -> Unit = {},
) {
    when (previewStatus) {
        CameraPreviewStatus.PERMISSION_REQUIRED -> CameraMessage(
            R.string.camera_permission_title, R.string.camera_permission_message,
            R.string.camera_permission_allow, onRequestCameraPermission, modifier
        )
        // A dismissed dialog and "don't ask again" look the same to the app, so asking again
        // stays available as a secondary action instead of trapping the user.
        CameraPreviewStatus.PERMISSION_BLOCKED -> CameraMessage(
            R.string.camera_permission_blocked_title, R.string.camera_permission_blocked_message,
            R.string.camera_permission_open_settings, onOpenAppSettings, modifier,
            secondaryAction = R.string.camera_permission_ask_again,
            onSecondaryClick = onRequestCameraPermission,
        )
        CameraPreviewStatus.FAILED -> CameraMessage(
            R.string.camera_unavailable_title, R.string.camera_unavailable_message,
            R.string.camera_retry, onRetry, modifier
        )
        else -> {
            val keepAwake = uiState.keepScreenAwakeWhileRecording && uiState.recordingInProgress
            Surface(
                modifier = (if (keepAwake) modifier.keepScreenOn() else modifier).fillMaxSize(),
                color = CameraPreviewBackground
            ) {
                Box(Modifier.fillMaxSize().testTag(CAMERA_SURFACE_TAG)) {
                    previewContent()
                    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        val landscape = maxWidth > maxHeight && maxHeight >= 272.dp
                        if (previewStatus == CameraPreviewStatus.READY &&
                            uiState.configuration is CameraConfigurationState.Ready) {
                            CameraOverlay(
                                uiState, landscape, canCapturePhoto, onAction,
                                onRequestCapturePermission, onOpenSettings, latestMediaContent,
                                landscapeControlSide
                            )
                        }
                        if (previewStatus == CameraPreviewStatus.STARTING ||
                            uiState.configuration is CameraConfigurationState.Loading) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(stringResource(R.string.camera_starting), color = cameraControlColors().content)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Accepted portrait composition (handoff section 11). All portrait placements derive from
 * these values so tests and future tweaks share one source.
 */
internal object PortraitOverlayMetrics {
    val edge = 8.dp
    val captureBottom = 8.dp
    /** Side controls (48 dp) share the capture slot's vertical centre: 8 + 80/2 - 48/2. */
    val sideControlBottom = 24.dp
    /** Preferred distance from the capture centre to the flash and lens centres. */
    val sideControlOffset = 84.dp
    val minSideControlOffset = 64.dp
    /** Settings and the mode selector sit on one line above the control row. */
    val secondaryRowBottom = 96.dp
    val modeSelectorStart = 64.dp
    val stripBottom = 152.dp
    val spineTop = 64.dp
    val spineWheelGap = 32.dp
    /** Clearance kept between the spine column and content to its left. */
    val spineClearance = SoundSpineWidth + 8.dp
}

@Composable
private fun BoxWithConstraintsScope.CameraOverlay(
    uiState: CameraUiState,
    landscape: Boolean,
    canCapturePhoto: Boolean,
    onAction: (CameraAction) -> Unit,
    requestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    latestMediaContent: @Composable () -> Unit,
    landscapeControlSide: CameraControlSide
) {
    val controls = CameraOverlayControls(
        uiState, canCapturePhoto, onAction, requestPermission, onOpenSettings, latestMediaContent
    )
    if (landscape) LandscapeCameraOverlay(controls, landscapeControlSide) else PortraitCameraOverlay(controls)
    Column(
        Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RecordingStatus(uiState.recordingState)
        when {
            uiState.recordingCommandFailure != null -> CameraStatusMessage(stringResource(R.string.camera_recording_action_failed), true)
            uiState.photoCapture is PhotoCaptureState.Failed -> CameraStatusMessage(stringResource(R.string.camera_photo_failed), true)
            uiState.videoCapture is VideoCaptureState.Failed -> CameraStatusMessage(stringResource(R.string.camera_video_failed), true)
            uiState.attentionSound.playbackState is com.civdevops.petcam.domain.audio.AttentionSoundPlaybackState.Failed -> CameraStatusMessage(stringResource(R.string.camera_attention_failed), true)
            uiState.photoCapture is PhotoCaptureState.Saved -> CameraStatusMessage(stringResource(R.string.camera_photo_saved), false)
            uiState.videoCapture is VideoCaptureState.Saved -> CameraStatusMessage(stringResource(R.string.camera_video_saved), false)
        }
    }
}

/** Shared inputs and derived enablement for both orientation overlays. */
private class CameraOverlayControls(
    val uiState: CameraUiState,
    val canCapturePhoto: Boolean,
    val onAction: (CameraAction) -> Unit,
    val requestPermission: () -> Unit,
    val onOpenSettings: () -> Unit,
    val latestMediaContent: @Composable () -> Unit
) {
    val ready = uiState.configuration as CameraConfigurationState.Ready
    val locked = uiState.recordingInProgress || uiState.photoShutterPressed ||
        uiState.photoCapture == PhotoCaptureState.Capturing
    val playbackEnabled = !uiState.photoShutterPressed &&
        uiState.photoCapture != PhotoCaptureState.Capturing &&
        uiState.recordingState != RecordingState.Preparing &&
        uiState.recordingState != RecordingState.Finalizing
}

@Composable
private fun BoxWithConstraintsScope.PortraitCameraOverlay(c: CameraOverlayControls) {
    val m = PortraitOverlayMetrics
    val state = c.uiState
    // Capture is mathematically centred; flash and lens are symmetric about it. The offset only
    // shrinks on very narrow windows so the lens never collides with the sound spine column.
    val sideOffset = (maxWidth / 2 - m.edge - SoundSpineWidth - 24.dp)
        .coerceIn(m.minSideControlOffset, m.sideControlOffset)
    val leftColumnWidth = maxWidth - m.modeSelectorStart - m.edge - m.spineClearance

    CameraSoundSpine(
        state = state.attentionSound,
        selectionEnabled = !c.locked,
        onAction = c.onAction,
        modifier = Modifier.align(Alignment.BottomEnd)
            .padding(end = m.edge, bottom = m.captureBottom, top = m.spineTop)
            .height((maxHeight - m.spineTop - m.captureBottom).coerceAtLeast(0.dp)),
        wheelGap = m.spineWheelGap,
        hapticsEnabled = state.hapticsEnabled
    )
    FixedSoundStrip(
        state = state.attentionSound,
        enabled = c.playbackEnabled,
        onAction = c.onAction,
        modifier = Modifier.align(Alignment.BottomEnd)
            .padding(end = m.edge + m.spineClearance, bottom = m.stripBottom)
            .width(leftColumnWidth.coerceIn(96.dp, 280.dp))
    )
    SettingsControl(
        true, c.onOpenSettings,
        Modifier.align(Alignment.BottomStart).padding(start = m.edge, bottom = m.secondaryRowBottom)
    )
    CameraModeSelector(
        state.captureMode, !c.locked, { c.onAction(CameraAction.SetCaptureMode(it)) },
        Modifier.align(Alignment.BottomStart)
            .padding(start = m.modeSelectorStart, bottom = m.secondaryRowBottom)
            .width(leftColumnWidth.coerceAtLeast(96.dp))
    )
    Box(
        Modifier.align(Alignment.BottomStart).padding(start = m.edge, bottom = m.sideControlBottom).size(48.dp)
            .testTag(LATEST_MEDIA_TAG),
        contentAlignment = Alignment.Center
    ) { c.latestMediaContent() }
    Box(
        Modifier.align(Alignment.BottomCenter).padding(bottom = m.sideControlBottom).offset(x = -sideOffset),
        contentAlignment = Alignment.Center
    ) { FlashSlot(state, c.onAction) }
    FixedCaptureSlot(
        state, c.canCapturePhoto, c.onAction, c.requestPermission,
        Modifier.align(Alignment.BottomCenter).padding(bottom = m.captureBottom)
    )
    Box(
        Modifier.align(Alignment.BottomCenter).padding(bottom = m.sideControlBottom).offset(x = sideOffset),
        contentAlignment = Alignment.Center
    ) { LensControl(c.ready.lens, !c.locked && c.ready.canSwitchLens, c.onAction) }
}

/**
 * Which side of the landscape window holds the action rail. Layout-direction relative:
 * [End] is the right side in LTR. This is the single seam for future handedness support;
 * a DataStore preference can later map onto it without touching camera or domain behaviour.
 */
internal enum class CameraControlSide { Start, End }

/** Accepted landscape composition (handoff section 12). */
internal object LandscapeOverlayMetrics {
    val railWidth = 96.dp
    /** Primary gap between every control on the rail. */
    val railGap = 8.dp
    val edge = 8.dp
    /** Capture envelope: fits the 80 dp shutter, 72 dp record button and the 96 dp Pause/Stop pill. */
    val captureSlot = DpSize(96.dp, 96.dp)
    val utilityRowHeight = 64.dp
    /**
     * Height needed for two stacked mode buttons above flash, capture slot and lens with 8 dp
     * gaps and edges: 8 + (48 + 8 + 48) + 8 + (48 + 8 + 96 + 8 + 48) + 8. Shorter windows use
     * the single mode toggle so nothing overlaps and the rail keeps one centreline.
     */
    val fullRailMinHeight = 336.dp
    val stripMinWidth = 160.dp
    val stripMaxWidth = 240.dp
}

@Composable
private fun BoxWithConstraintsScope.LandscapeCameraOverlay(c: CameraOverlayControls, side: CameraControlSide) {
    val m = LandscapeOverlayMetrics
    val state = c.uiState
    val railAtEnd = side == CameraControlSide.End
    val compactModes = maxHeight < m.fullRailMinHeight

    Column(
        modifier = Modifier.align(if (railAtEnd) Alignment.TopEnd else Alignment.TopStart)
            .width(m.railWidth)
            .fillMaxHeight()
            .padding(vertical = m.edge)
            .testTag(LANDSCAPE_ACTION_RAIL_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        CameraModeRail(
            state.captureMode, !c.locked, { c.onAction(CameraAction.SetCaptureMode(it)) },
            compact = compactModes
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(m.railGap)
        ) {
            FlashSlot(state, c.onAction)
            FixedCaptureSlot(
                state, c.canCapturePhoto, c.onAction, c.requestPermission,
                size = m.captureSlot,
                recordingArrangement = RecordingControlsArrangement.Stacked
            )
            LensControl(c.ready.lens, !c.locked && c.ready.canSwitchLens, c.onAction)
        }
    }

    SettingsControl(
        true, c.onOpenSettings,
        Modifier.align(if (railAtEnd) Alignment.TopStart else Alignment.TopEnd).padding(m.edge)
    )

    // Utility cluster: thumbnail + selected sound/play sit together at the edge opposite the
    // rail; the horizontal sound tray fills the space up to the rail.
    val utilityWidth = (maxWidth - m.railWidth - m.edge).coerceAtLeast(0.dp)
    val stripWidth = (utilityWidth * 0.3f).coerceIn(m.stripMinWidth, m.stripMaxWidth)
    Row(
        modifier = Modifier.align(if (railAtEnd) Alignment.BottomStart else Alignment.BottomEnd)
            .padding(bottom = m.edge)
            .padding(start = if (railAtEnd) m.edge else m.railWidth, end = if (railAtEnd) m.railWidth else m.edge)
            .width(utilityWidth)
            .height(m.utilityRowHeight),
        horizontalArrangement = Arrangement.spacedBy(m.railGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val thumbnail: @Composable () -> Unit = {
            Box(Modifier.size(48.dp).testTag(LATEST_MEDIA_TAG), contentAlignment = Alignment.Center) {
                c.latestMediaContent()
            }
        }
        val strip: @Composable () -> Unit = {
            FixedSoundStrip(state.attentionSound, c.playbackEnabled, c.onAction, Modifier.width(stripWidth))
        }
        val tray: @Composable RowScope.() -> Unit = {
            CameraSoundTray(
                state = state.attentionSound,
                selectionEnabled = !c.locked,
                onAction = c.onAction,
                modifier = Modifier.weight(1f),
                hapticsEnabled = state.hapticsEnabled,
                listLeading = railAtEnd
            )
        }
        if (railAtEnd) {
            thumbnail(); strip(); tray()
        } else {
            tray(); strip(); thumbnail()
        }
    }
}

@Composable
private fun FixedCaptureSlot(
    state: CameraUiState,
    canCapturePhoto: Boolean,
    onAction: (CameraAction) -> Unit,
    requestPermission: () -> Unit,
    modifier: Modifier = Modifier,
    size: DpSize = DpSize(96.dp, 80.dp),
    recordingArrangement: RecordingControlsArrangement = RecordingControlsArrangement.SideBySide
) {
    // One envelope for every photo/video/recording state so neighbouring controls never move.
    Box(modifier.size(size).testTag(CAPTURE_SLOT_TAG), contentAlignment = Alignment.Center) {
        if (state.captureMode == CaptureMode.PHOTO) PhotoShutterButton(
            state.photoCapture != PhotoCaptureState.Capturing, state.photoShutterPressed,
            canCapturePhoto, onAction, requestPermission
        ) else CameraVideoControls(state, onAction, arrangement = recordingArrangement)
    }
}

@Composable
private fun FlashSlot(state: CameraUiState, onAction: (CameraAction) -> Unit) {
    val ready = state.configuration as CameraConfigurationState.Ready
    if (state.captureMode == CaptureMode.PHOTO) PhotoFlashControl(ready, onAction)
    else VideoTorchControl(
        ready, state.videoTorchEnabled,
        state.recordingState != RecordingState.Preparing && state.recordingState != RecordingState.Finalizing,
        onAction
    )
}

@Composable
private fun SettingsControl(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    CameraIconButton(
        Icons.Rounded.Settings, stringResource(R.string.camera_settings), onClick,
        modifier = modifier.testTag(SETTINGS_CONTROL_TEST_TAG), enabled = enabled
    )
}

@Composable
internal fun LatestMediaPlaceholder() {
    Icon(
        Icons.Rounded.PhotoLibrary,
        stringResource(R.string.camera_latest_media_unavailable),
        tint = cameraControlColors().content,
        modifier = Modifier.size(32.dp)
    )
}

@Composable
private fun CameraMessage(
    title: Int,
    message: Int,
    action: Int,
    onClick: () -> Unit,
    modifier: Modifier,
    secondaryAction: Int? = null,
    onSecondaryClick: () -> Unit = {},
) {
    Surface(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(message), modifier = Modifier.padding(vertical = 16.dp))
            Button(onClick) { Text(stringResource(action)) }
            if (secondaryAction != null) {
                TextButton(onSecondaryClick) { Text(stringResource(secondaryAction)) }
            }
        }
    }
}
