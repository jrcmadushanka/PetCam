package com.civdevops.petcam.feature.gallery

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem

sealed interface GalleryUiState {
    data object Loading : GalleryUiState

    data object Empty : GalleryUiState

    data class Content(val items: List<MediaItem>) : GalleryUiState

    /** Media could not be read. Raw errors stay in logs, never in UI. */
    data object Error : GalleryUiState
}

/** Adding items from the user's photos, independent of what the grid is showing. */
data class GalleryImportState(
    val importing: Boolean = false,
    val notice: GalleryNotice? = null,
)

/** One-off message after an add, shown once and then cleared with [GalleryAction.NoticeShown]. */
sealed interface GalleryNotice {
    data class Added(val count: Int, val failed: Int = 0) : GalleryNotice

    data object AlreadyAdded : GalleryNotice

    data object AddFailed : GalleryNotice

    /** Too many added items; remove some to make room. */
    data object LimitReached : GalleryNotice

    data object PickerUnavailable : GalleryNotice
}

sealed interface GalleryAction {
    data object Retry : GalleryAction

    /** The photo picker returned these items (empty when the user backed out). */
    data class Import(val ids: List<MediaId>) : GalleryAction

    data object PickerUnavailable : GalleryAction

    data object NoticeShown : GalleryAction
}
