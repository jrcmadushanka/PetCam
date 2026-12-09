package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButton
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButtonTone
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.model.camera.RecordingState

internal const val RECORDING_CONTROL_GROUP_TAG = "camera_recording_controls"
internal const val RECORDING_TIMER_TAG = "camera_recording_timer"

/** How Pause/Resume and Stop are arranged inside the fixed capture slot. */
internal enum class RecordingControlsArrangement {
    /** Portrait: the accepted side-by-side pair. */
    SideBySide,

    /** Landscape: one attached vertical pill on the action rail. */
    Stacked
}

/**
 * Video capture control. Fills the caller's fixed capture slot so Idle, Preparing, Recording,
 * Paused and Finalizing all occupy the same envelope and never move neighbouring controls.
 */
@Composable
internal fun CameraVideoControls(
    uiState: CameraUiState,
    onAction: (CameraAction) -> Unit,
    modifier: Modifier = Modifier,
    arrangement: RecordingControlsArrangement = RecordingControlsArrangement.SideBySide
) {
    val ready = uiState.configuration as? CameraConfigurationState.Ready ?: return
    val haptics = LocalHapticFeedback.current
    fun dispatch(action: CameraAction) {
        if (uiState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onAction(action)
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (val state = uiState.recordingState) {
            is RecordingState.Recording, is RecordingState.Paused -> {
                val paused = state is RecordingState.Paused
                val pauseOrResume: @Composable () -> Unit = {
                    CameraIconButton(
                        imageVector = if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = stringResource(
                            if (paused) R.string.camera_resume_recording else R.string.camera_pause_recording
                        ),
                        onClick = {
                            dispatch(if (paused) CameraAction.ResumeVideoRecording else CameraAction.PauseVideoRecording)
                        },
                        tone = CameraIconButtonTone.Accent
                    )
                }
                val stop: @Composable () -> Unit = {
                    CameraIconButton(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = stringResource(R.string.camera_stop_recording),
                        onClick = { dispatch(CameraAction.StopVideoRecording) },
                        tone = CameraIconButtonTone.Recording
                    )
                }
                when (arrangement) {
                    RecordingControlsArrangement.SideBySide ->
                        Row(Modifier.testTag(RECORDING_CONTROL_GROUP_TAG)) { pauseOrResume(); stop() }

                    RecordingControlsArrangement.Stacked -> Surface(
                        modifier = Modifier.testTag(RECORDING_CONTROL_GROUP_TAG),
                        shape = RoundedCornerShape(percent = 50),
                        color = cameraControlColors().container
                    ) {
                        // Attached: no gap, one pill container; each target stays 48 dp.
                        Column { pauseOrResume(); stop() }
                    }
                }
            }

            else -> {
                val busy = state == RecordingState.Preparing || state == RecordingState.Finalizing
                CameraIconButton(
                    imageVector = if (busy) Icons.Rounded.HourglassTop else Icons.Rounded.FiberManualRecord,
                    contentDescription = stringResource(
                        when {
                            state == RecordingState.Preparing -> R.string.camera_recording_starting
                            state == RecordingState.Finalizing -> R.string.camera_recording_saving
                            !ready.videoSupported -> R.string.camera_video_unavailable
                            else -> R.string.camera_start_recording
                        }
                    ),
                    onClick = { dispatch(CameraAction.StartVideoRecording) },
                    enabled = !busy && ready.videoSupported,
                    tone = CameraIconButtonTone.Recording,
                    size = 72.dp,
                    iconSize = 28.dp
                )
            }
        }
    }
}

@Composable
internal fun RecordingStatus(state: RecordingState) {
    val elapsed = when (state) {
        is RecordingState.Recording -> state.elapsedMillis
        is RecordingState.Paused -> state.elapsedMillis
        else -> return
    }
    CameraStatusMessage(
        formatRecordingDuration(elapsed),
        false,
        // Deliberately not a live region: the timer is read on focus, not announced every second.
        Modifier.testTag(RECORDING_TIMER_TAG)
    )
}

@Composable
internal fun CameraStatusMessage(message: String, error: Boolean, modifier: Modifier = Modifier) {
    val colors = cameraControlColors()
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (error) colors.errorContainer else colors.container,
        contentColor = if (error) colors.errorContent else colors.content
    ) {
        Text(message, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium)
    }
}

internal fun formatRecordingDuration(elapsedMillis: Long): String {
    val seconds = elapsedMillis.coerceAtLeast(0) / 1_000
    return "${(seconds / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
}
