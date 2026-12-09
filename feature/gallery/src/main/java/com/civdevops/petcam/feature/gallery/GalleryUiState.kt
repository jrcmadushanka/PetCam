package com.civdevops.petcam.feature.gallery

import com.civdevops.petcam.core.model.media.MediaItem

sealed interface GalleryUiState {
    data object Loading : GalleryUiState

    data object Empty : GalleryUiState

    data class Content(val items: List<MediaItem>) : GalleryUiState

    /** Media could not be read. Raw errors stay in logs, never in UI. */
    data object Error : GalleryUiState
}

sealed interface GalleryAction {
    data object Retry : GalleryAction
}
