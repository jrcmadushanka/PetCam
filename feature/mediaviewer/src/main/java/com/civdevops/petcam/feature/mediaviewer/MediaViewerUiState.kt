package com.civdevops.petcam.feature.mediaviewer

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget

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
        /** Installed quick-share apps that accept this item's MIME type, preferred first. */
        val quickShareTargets: List<QuickShareTarget> = emptyList(),
        val shareFailed: Boolean = false,
        /** Every item the viewer can swipe through, in gallery order. */
        val items: List<MediaItem> = listOf(item),
    ) : MediaViewerUiState {
        /** Position of [item] within [items]. */
        val index: Int get() = items.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    }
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

    /** Share via [target], or the Android Sharesheet when null. */
    data class Share(val target: QuickShareTarget?) : MediaViewerAction
    data object ShareErrorShown : MediaViewerAction

    /** The user swiped to another item. */
    data class ShowItem(val id: MediaId) : MediaViewerAction
}
