package com.civdevops.petcam.feature.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.civdevops.petcam.core.model.MediaId

@Composable
fun GalleryRoute(
    onBack: () -> Unit,
    onOpenMedia: (MediaId) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GalleryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    GalleryScreen(
        uiState = uiState,
        onBack = onBack,
        onOpenMedia = onOpenMedia,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}
