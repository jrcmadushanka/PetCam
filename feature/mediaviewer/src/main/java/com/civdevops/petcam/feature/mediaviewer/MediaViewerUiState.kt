package com.civdevops.petcam.feature.mediaviewer

import com.civdevops.petcam.core.model.media.MediaItem

sealed interface MediaViewerUiState {
    data object Loading : MediaViewerUiState

    /** The item no longer exists (deleted elsewhere or never existed). */
    data object Missing : MediaViewerUiState

    /** The user deleted the item here; the route navigates back. */
    data object Deleted : MediaViewerUiState

    data class Ready(
        val item: MediaItem,
        val confirmDeleteVisible: Boolean = false,
        val deleting: Boolean = false,
        val deleteError: DeleteError? = null,
    ) : MediaViewerUiState
}

enum class DeleteError {
    /** Android refused (e.g. the item belongs to another app). */
    NotPermitted,
    Failed,
}

sealed interface MediaViewerAction {
    /** Delete pressed: confirms first when the "confirm delete" setting is on. */
    data object Delete : MediaViewerAction
    data object ConfirmDelete : MediaViewerAction
    data object DismissDelete : MediaViewerAction
    data object DeleteErrorShown : MediaViewerAction
}
