package com.civdevops.petcam.feature.gallery

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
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
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    // The system photo picker: Pet Cam only gets access to what the user picks.
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { uris ->
        viewModel.onAction(GalleryAction.Import(uris.map { MediaId(it.toString()) }))
    }
    GalleryScreen(
        uiState = uiState,
        onBack = onBack,
        onOpenMedia = onOpenMedia,
        onAction = viewModel::onAction,
        modifier = modifier,
        importState = importState,
        onAddFromPhotos = {
            try {
                picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo))
            } catch (error: ActivityNotFoundException) {
                viewModel.onAction(GalleryAction.PickerUnavailable)
            }
        },
    )
}
