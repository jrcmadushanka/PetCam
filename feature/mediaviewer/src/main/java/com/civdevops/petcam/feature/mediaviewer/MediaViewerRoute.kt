package com.civdevops.petcam.feature.mediaviewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem

@Composable
fun MediaViewerRoute(
    mediaId: MediaId,
    onBack: () -> Unit,
    onShare: ((MediaItem) -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: MediaViewerViewModel = hiltViewModel<MediaViewerViewModel, MediaViewerViewModel.Factory>(
        key = mediaId.rawValue,
        creationCallback = { factory -> factory.create(mediaId.rawValue) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    // Deleting here closes the viewer; the gallery refreshes from MediaStore on its own.
    LaunchedEffect(uiState is MediaViewerUiState.Deleted) {
        if (uiState is MediaViewerUiState.Deleted) currentOnBack()
    }
    MediaViewerScreen(
        uiState = uiState,
        onBack = onBack,
        onShare = onShare,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}
