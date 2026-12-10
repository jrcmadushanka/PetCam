package com.civdevops.petcam.feature.mediaviewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.repository.MediaRepository
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import com.civdevops.petcam.domain.share.ShareLaunchResult
import com.civdevops.petcam.domain.usecase.settings.ObserveSettingsUseCase
import com.civdevops.petcam.domain.usecase.share.GetQuickShareTargetsUseCase
import com.civdevops.petcam.domain.usecase.share.ShareMediaUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Viewer state for one media item. The item id arrives from the navigation key, so the same
 * item is restored after rotation and process recreation.
 */
@HiltViewModel(assistedFactory = MediaViewerViewModel.Factory::class)
class MediaViewerViewModel @AssistedInject constructor(
    @Assisted mediaIdValue: String,
    observeGalleryMedia: ObserveGalleryMediaUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val mediaRepository: MediaRepository,
    private val shareMedia: ShareMediaUseCase,
    private val getQuickShareTargets: GetQuickShareTargetsUseCase,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(mediaId: String): MediaViewerViewModel
    }

    private val mediaId = MediaId(mediaIdValue)
    private val deletion = MutableStateFlow(DeletionState())
    private val shareFailed = MutableStateFlow(false)

    private data class DeletionState(
        val confirmVisible: Boolean = false,
        val inProgress: Boolean = false,
        val deleted: Boolean = false,
        val error: DeleteError? = null,
    )

    // Observing (not one-shot loading) closes the viewer if the item disappears elsewhere.
    private val item = observeGalleryMedia()
        .map { items -> items.firstOrNull { it.id == mediaId } }
        .distinctUntilChanged()

    // Re-resolved per MIME type; quick targets that can't take this file are never offered.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val quickTargets = item
        .map { it?.mimeType }
        .distinctUntilChanged()
        .mapLatest { mime -> if (mime == null) emptyList() else getQuickShareTargets(mime) }
        .onStart { emit(emptyList()) }

    val uiState: StateFlow<MediaViewerUiState> = combine(
        item,
        deletion,
        quickTargets,
        shareFailed,
    ) { item, deletion, targets, shareFailed ->
        when {
            deletion.deleted -> MediaViewerUiState.Deleted
            item == null -> MediaViewerUiState.Missing
            else -> MediaViewerUiState.Ready(
                item = item,
                confirmDeleteVisible = deletion.confirmVisible,
                deleting = deletion.inProgress,
                deleteError = deletion.error,
                quickShareTargets = targets,
                shareFailed = shareFailed,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaViewerUiState.Loading)

    fun onAction(action: MediaViewerAction) {
        when (action) {
            MediaViewerAction.Delete -> viewModelScope.launch {
                if (deletion.value.inProgress) return@launch
                val confirm = observeSettings().first().experience.confirmDelete
                if (confirm) deletion.update { it.copy(confirmVisible = true) } else delete()
            }

            MediaViewerAction.ConfirmDelete -> viewModelScope.launch {
                deletion.update { it.copy(confirmVisible = false) }
                delete()
            }

            MediaViewerAction.DismissDelete -> deletion.update { it.copy(confirmVisible = false) }
            MediaViewerAction.DeleteErrorShown -> deletion.update { it.copy(error = null) }
            is MediaViewerAction.Share -> viewModelScope.launch {
                val result = shareMedia(mediaId, action.target)
                if (result is ShareLaunchResult.Failed) shareFailed.value = true
            }
            MediaViewerAction.ShareErrorShown -> shareFailed.value = false
        }
    }

    private suspend fun delete() {
        if (deletion.value.inProgress) return
        deletion.update { it.copy(inProgress = true, error = null) }
        val result = mediaRepository.deleteMedia(mediaId)
        deletion.update {
            when (result) {
                MediaDeleteResult.Deleted, MediaDeleteResult.NotFound -> it.copy(inProgress = false, deleted = true)
                MediaDeleteResult.NotPermitted -> it.copy(inProgress = false, error = DeleteError.NotPermitted)
                MediaDeleteResult.Failed -> it.copy(inProgress = false, error = DeleteError.Failed)
            }
        }
    }
}
