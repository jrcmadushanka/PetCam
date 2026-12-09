package com.civdevops.petcam.feature.gallery

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Newest gallery item for the camera's thumbnail slot; null when there is none. */
@HiltViewModel
class LatestMediaViewModel @Inject constructor(
    observeGalleryMedia: ObserveGalleryMediaUseCase,
) : ViewModel() {
    val latest: StateFlow<MediaItem?> = observeGalleryMedia()
        .map<List<MediaItem>, MediaItem?> { it.firstOrNull() }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * Camera thumbnail that opens the gallery. Shows the newest capture and updates automatically
 * after a photo or video is saved.
 */
@Composable
fun LatestMediaButton(
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LatestMediaViewModel = hiltViewModel(),
) {
    val latest by viewModel.latest.collectAsStateWithLifecycle()
    LatestMediaButton(latest = latest, onOpenGallery = onOpenGallery, modifier = modifier)
}

@Composable
fun LatestMediaButton(latest: MediaItem?, onOpenGallery: () -> Unit, modifier: Modifier = Modifier) {
    val colors = cameraControlColors()
    val label = stringResource(R.string.gallery_open_gallery)
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .border(2.dp, colors.content, CircleShape)
            .clickable(role = Role.Button, onClick = onOpenGallery)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (latest == null) {
            Icon(Icons.Rounded.PhotoLibrary, null, tint = colors.content, modifier = Modifier.size(24.dp))
        } else {
            AsyncImage(
                model = latest.id.rawValue,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp),
            )
        }
    }
}
