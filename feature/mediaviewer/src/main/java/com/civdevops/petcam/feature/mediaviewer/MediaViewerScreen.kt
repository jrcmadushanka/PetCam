package com.civdevops.petcam.feature.mediaviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.civdevops.petcam.core.designsystem.component.camera.CameraIconButton
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.designsystem.theme.CameraPreviewBackground
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget

const val VIEWER_PHOTO_TAG = "viewer_photo"
const val VIEWER_VIDEO_TAG = "viewer_video"
const val VIEWER_MISSING_TAG = "viewer_missing"

/**
 * Stateless viewer. Share opens the Android Sharesheet, or a small menu when installed
 * quick-share apps can take this file. [videoContent] is injectable so UI tests need no
 * real decoder.
 */
@Composable
fun MediaViewerScreen(
    uiState: MediaViewerUiState,
    onBack: () -> Unit,
    onAction: (MediaViewerAction) -> Unit,
    modifier: Modifier = Modifier,
    videoContent: @Composable (MediaItem.Video) -> Unit = { VideoPlayer(it.id.rawValue) },
) {
    val snackbar = remember { SnackbarHostState() }
    Box(modifier.fillMaxSize().background(CameraPreviewBackground)) {
        when (uiState) {
            MediaViewerUiState.Loading, MediaViewerUiState.Deleted ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))

            MediaViewerUiState.Missing -> MissingMessage(onBack, Modifier.align(Alignment.Center))

            is MediaViewerUiState.Ready -> {
                when (val item = uiState.item) {
                    is MediaItem.Photo -> ZoomableImage(
                        model = item.id.rawValue,
                        contentDescription = stringResource(R.string.viewer_photo),
                        modifier = Modifier.testTag(VIEWER_PHOTO_TAG),
                    )

                    is MediaItem.Video -> Box(Modifier.fillMaxSize().testTag(VIEWER_VIDEO_TAG)) { videoContent(item) }
                }
                if (uiState.confirmDeleteVisible) DeleteDialog(uiState.item, onAction)
                if (uiState.deleting) CircularProgressIndicator(Modifier.align(Alignment.Center))
                val errorMessage = uiState.deleteError?.let {
                    stringResource(
                        when (it) {
                            DeleteError.NotPermitted -> R.string.viewer_delete_not_permitted
                            DeleteError.Failed -> R.string.viewer_delete_failed
                        },
                    )
                }
                LaunchedEffect(errorMessage) {
                    if (errorMessage != null) {
                        snackbar.showSnackbar(errorMessage)
                        onAction(MediaViewerAction.DeleteErrorShown)
                    }
                }
                val shareError = if (uiState.shareFailed) stringResource(R.string.viewer_share_failed) else null
                LaunchedEffect(shareError) {
                    if (shareError != null) {
                        snackbar.showSnackbar(shareError)
                        onAction(MediaViewerAction.ShareErrorShown)
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CameraIconButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.viewer_back), onBack)
            Box(Modifier.weight(1f))
            val ready = uiState as? MediaViewerUiState.Ready
            if (ready != null) {
                ShareButton(ready.quickShareTargets, enabled = !ready.deleting, onAction = onAction)
                CameraIconButton(
                    Icons.Rounded.Delete,
                    stringResource(R.string.viewer_delete),
                    { onAction(MediaViewerAction.Delete) },
                    enabled = !ready.deleting,
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

@Composable
private fun ShareButton(
    targets: List<QuickShareTarget>,
    enabled: Boolean,
    onAction: (MediaViewerAction) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        CameraIconButton(
            Icons.Rounded.Share,
            stringResource(R.string.viewer_share),
            {
                // No quick targets: the Sharesheet is the only (and guaranteed) path.
                if (targets.isEmpty()) onAction(MediaViewerAction.Share(null)) else menuOpen = true
            },
            enabled = enabled,
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            targets.forEach { target ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.viewer_share_to, quickShareTargetLabel(target))) },
                    onClick = {
                        menuOpen = false
                        onAction(MediaViewerAction.Share(target))
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.viewer_share_more)) },
                onClick = {
                    menuOpen = false
                    onAction(MediaViewerAction.Share(null))
                },
            )
        }
    }
}

@Composable
private fun quickShareTargetLabel(target: QuickShareTarget): String = stringResource(
    when (target) {
        QuickShareTarget.TIKTOK -> R.string.share_target_tiktok
        QuickShareTarget.CAPCUT -> R.string.share_target_capcut
        QuickShareTarget.INSTAGRAM -> R.string.share_target_instagram
        QuickShareTarget.WHATSAPP -> R.string.share_target_whatsapp
    },
)

@Composable
private fun DeleteDialog(item: MediaItem, onAction: (MediaViewerAction) -> Unit) {
    val isVideo = item is MediaItem.Video
    AlertDialog(
        onDismissRequest = { onAction(MediaViewerAction.DismissDelete) },
        title = { Text(stringResource(if (isVideo) R.string.viewer_delete_video_title else R.string.viewer_delete_photo_title)) },
        text = { Text(stringResource(R.string.viewer_delete_body)) },
        confirmButton = {
            TextButton(onClick = { onAction(MediaViewerAction.ConfirmDelete) }) {
                Text(stringResource(R.string.viewer_delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(MediaViewerAction.DismissDelete) }) {
                Text(stringResource(R.string.viewer_delete_cancel))
            }
        },
    )
}

@Composable
private fun MissingMessage(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = cameraControlColors()
    Column(
        modifier.padding(32.dp).testTag(VIEWER_MISSING_TAG),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.HideImage, null, Modifier.size(56.dp), tint = colors.content)
        Text(
            stringResource(R.string.viewer_missing),
            color = colors.content,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onBack) { Text(stringResource(R.string.viewer_missing_back)) }
    }
}
