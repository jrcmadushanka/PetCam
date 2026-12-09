package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButton
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButtonTone
import com.civdevops.petcam.core.designsystem.theme.PetCamSpacing
import com.civdevops.petcam.core.model.camera.CaptureMode

internal const val PHOTO_MODE_TEST_TAG = "camera_mode_photo"
internal const val VIDEO_MODE_TEST_TAG = "camera_mode_video"
internal const val MODE_TOGGLE_TEST_TAG = "camera_mode_toggle"

private val captureModes = listOf(CaptureMode.PHOTO, CaptureMode.VIDEO)

/**
 * Portrait mode selector: the accepted horizontal segmented Photo/Video control.
 * Landscape uses [CameraModeRail] instead; portrait must never use the icon rail.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CameraModeSelector(
    selectedMode: CaptureMode,
    enabled: Boolean,
    onSelected: (CaptureMode) -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        captureModes.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = selectedMode == mode,
                onClick = { onSelected(mode) },
                enabled = enabled,
                shape = SegmentedButtonDefaults.itemShape(index = index, count = captureModes.size),
                modifier = Modifier.testTag(mode.testTag),
                icon = { Icon(imageVector = mode.icon, contentDescription = null) },
                label = { Text(text = stringResource(mode.labelRes)) }
            )
        }
    }
}

/**
 * Landscape mode selector on the action rail: icon-only Photo and Video stacked vertically.
 * When [compact] (short windows) it becomes one toggle so the rail never overlaps.
 */
@Composable
internal fun CameraModeRail(
    selectedMode: CaptureMode,
    enabled: Boolean,
    onSelected: (CaptureMode) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (compact) {
        val next = if (selectedMode == CaptureMode.PHOTO) CaptureMode.VIDEO else CaptureMode.PHOTO
        CameraIconButton(
            imageVector = selectedMode.icon,
            contentDescription = stringResource(R.string.camera_mode_toggle),
            stateDescription = stringResource(selectedMode.labelRes),
            onClick = { onSelected(next) },
            modifier = modifier.testTag(MODE_TOGGLE_TEST_TAG),
            enabled = enabled,
            tone = CameraIconButtonTone.Accent
        )
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PetCamSpacing.small)) {
        captureModes.forEach { mode ->
            val selected = mode == selectedMode
            CameraIconButton(
                imageVector = mode.icon,
                contentDescription = stringResource(mode.labelRes),
                onClick = { if (!selected) onSelected(mode) },
                modifier = Modifier.testTag(mode.testTag),
                enabled = enabled,
                tone = if (selected) CameraIconButtonTone.Accent else CameraIconButtonTone.Neutral,
                isSelected = selected
            )
        }
    }
}

private val CaptureMode.icon: ImageVector
    get() = when (this) {
        CaptureMode.PHOTO -> Icons.Rounded.PhotoCamera
        CaptureMode.VIDEO -> Icons.Rounded.Videocam
    }

private val CaptureMode.labelRes: Int
    get() = when (this) {
        CaptureMode.PHOTO -> R.string.camera_mode_photo
        CaptureMode.VIDEO -> R.string.camera_mode_video
    }

private val CaptureMode.testTag: String
    get() = when (this) {
        CaptureMode.PHOTO -> PHOTO_MODE_TEST_TAG
        CaptureMode.VIDEO -> VIDEO_MODE_TEST_TAG
    }
