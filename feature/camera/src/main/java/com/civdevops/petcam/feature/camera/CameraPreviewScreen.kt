package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButton
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.designsystem.theme.CameraPreviewBackground
import com.civdevops.petcam.core.model.camera.CaptureMode
import com.civdevops.petcam.core.model.camera.RecordingState

internal const val CAPTURE_SLOT_TAG = "camera_capture_slot"
internal const val CAMERA_SURFACE_TAG = "camera_single_surface"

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
    latestMediaContent: @Composable () -> Unit = { LatestMediaPlaceholder() }
) {
    CameraPreviewScreenContent(
        previewStatus, uiState, currentCameraLayoutMode(), onAction,
        onRequestCameraPermission, onRetry, previewContent, modifier,
        canCapturePhoto, onRequestCapturePermission, onOpenSettings, latestMediaContent
    )
}

@Composable
internal fun CameraPreviewScreenContent(
    previewStatus: CameraPreviewStatus,
    uiState: CameraUiState,
    layoutMode: CameraLayoutMode,
    onAction: (CameraAction) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRetry: () -> Unit,
    previewContent: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    canCapturePhoto: Boolean,
    onRequestCapturePermission: () -> Unit,
    onOpenSettings: () -> Unit,
    latestMediaContent: @Composable () -> Unit = { LatestMediaPlaceholder() }
) {
    when (previewStatus) {
        CameraPreviewStatus.PERMISSION_REQUIRED -> CameraMessage(
            R.string.camera_permission_title, R.string.camera_permission_message,
            R.string.camera_permission_allow, onRequestCameraPermission, modifier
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
                                onRequestCapturePermission, onOpenSettings, latestMediaContent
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

@Composable
private fun BoxWithConstraintsScope.CameraOverlay(
    uiState: CameraUiState,
    landscape: Boolean,
    canCapturePhoto: Boolean,
    onAction: (CameraAction) -> Unit,
    requestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    latestMediaContent: @Composable () -> Unit
) {
    val ready = uiState.configuration as CameraConfigurationState.Ready
    val locked = uiState.recordingInProgress || uiState.photoShutterPressed ||
        uiState.photoCapture == PhotoCaptureState.Capturing
    val playbackEnabled = !uiState.photoShutterPressed &&
        uiState.photoCapture != PhotoCaptureState.Capturing &&
        uiState.recordingState != RecordingState.Preparing &&
        uiState.recordingState != RecordingState.Finalizing
    var scrolling by remember { mutableStateOf(false) }
    val spineRight = if (landscape) 128.dp else 8.dp
    val stripBottom = if (landscape) 120.dp else 152.dp
    CameraSoundSpine(
        uiState.attentionSound, !locked, onAction, { scrolling = it },
        Modifier.align(Alignment.BottomEnd)
            .padding(end = spineRight, bottom = 8.dp, top = 64.dp)
            .height((maxHeight - 72.dp).coerceAtLeast(0.dp)),
        wheelGap = if (landscape) 0.dp else 32.dp,
        hapticsEnabled = uiState.hapticsEnabled
    )
    if (scrolling) Box(
        Modifier.align(Alignment.BottomEnd)
            .padding(end = spineRight + 32.dp, bottom = stripBottom + 24.dp)
            .width((maxWidth - spineRight - 48.dp).coerceIn(0.dp, 320.dp))
            .height(1.dp).background(cameraControlColors().selectedContainer)
            .testTag(SOUND_SELECTION_LINE_TAG)
    )
    FixedSoundStrip(
        uiState.attentionSound, playbackEnabled, onAction,
        Modifier.align(Alignment.BottomEnd)
            .padding(end = spineRight + 72.dp, bottom = stripBottom)
            .width((maxWidth - spineRight - 136.dp).coerceIn(96.dp, 280.dp))
    )
    if (landscape) {
        CameraModeSelector(
            uiState.captureMode, !locked, { onAction(CameraAction.SetCaptureMode(it)) },
            Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp)
        )
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlashSlot(uiState, onAction)
            FixedCaptureSlot(uiState, canCapturePhoto, onAction, requestPermission)
            LensControl(ready.lens, !locked && ready.canSwitchLens, onAction)
        }
        Column(
            Modifier.align(Alignment.BottomStart).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsControl(true, onOpenSettings)
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { latestMediaContent() }
        }
    } else {
        SettingsControl(
            true, onOpenSettings,
            Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 88.dp)
        )
        CameraModeSelector(
            uiState.captureMode, !locked, { onAction(CameraAction.SetCaptureMode(it)) },
            Modifier.align(Alignment.BottomStart).padding(start = 64.dp, end = 80.dp, bottom = 96.dp)
                .width((maxWidth - 144.dp).coerceAtLeast(96.dp))
        )
        Row(
            Modifier.align(Alignment.BottomStart)
                .padding(start = 8.dp, end = 72.dp, bottom = 8.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { latestMediaContent() }
            FlashSlot(uiState, onAction)
            FixedCaptureSlot(uiState, canCapturePhoto, onAction, requestPermission)
            LensControl(ready.lens, !locked && ready.canSwitchLens, onAction)
        }
    }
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

@Composable
private fun FixedCaptureSlot(state: CameraUiState, canCapturePhoto: Boolean, onAction: (CameraAction) -> Unit, requestPermission: () -> Unit) {
    Box(Modifier.size(width = 96.dp, height = 80.dp).testTag(CAPTURE_SLOT_TAG), contentAlignment = Alignment.Center) {
        if (state.captureMode == CaptureMode.PHOTO) PhotoShutterButton(
            state.photoCapture != PhotoCaptureState.Capturing, state.photoShutterPressed,
            canCapturePhoto, onAction, requestPermission
        ) else CameraVideoControls(state, onAction)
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
private fun CameraMessage(title: Int, message: Int, action: Int, onClick: () -> Unit, modifier: Modifier) {
    Surface(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(message), modifier = Modifier.padding(vertical = 16.dp))
            Button(onClick) { Text(stringResource(action)) }
        }
    }
}
