package com.civdevops.petcam.feature.mediaviewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.repository.MediaRepository
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import com.civdevops.petcam.domain.share.ShareLaunchResult
import com.civdevops.petcam.domain.usecase.settings.ObserveSettingsUseCase
import com.civdevops.petcam.domain.usecase.share.GetQuickShareTargetsUseCase
import com.civdevops.petcam.domain.usecase.share.ShareMediaUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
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
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Viewer state. The navigation key names the item that was opened; swiping moves through the
 * rest of the gallery. The item on screen is kept in [SavedStateHandle], so the one the user
 * swiped to survives rotation and process recreation.
 */
@HiltViewModel(assistedFactory = MediaViewerViewModel.Factory::class)
class MediaViewerViewModel @AssistedInject constructor(
    @Assisted mediaIdValue: String,
    observeGalleryMedia: ObserveGalleryMediaUseCase,
    private val observeSettings: ObserveSettingsUseCase,
    private val mediaRepository: MediaRepository,
    private val shareMedia: ShareMediaUseCase,
    private val getQuickShareTargets: GetQuickShareTargetsUseCase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(mediaId: String): MediaViewerViewModel
    }

    private val currentId = savedStateHandle.getMutableStateFlow(KEY_CURRENT_ITEM, mediaIdValue)
    private val deletion = MutableStateFlow(DeletionState())

    // Where the current item sat, so a removed item can be replaced by its neighbour.
    private var lastIndex = 0
    private var currentWasShown = false
    private val shareFailed = MutableStateFlow(false)

    private data class DeletionState(
        val confirmVisible: Boolean = false,
        val inProgress: Boolean = false,
        val deleted: Boolean = false,
        val error: DeleteError? = null,
    )

    private data class Position(val items: List<MediaItem>, val current: MediaItem?)

    // Observing (not one-shot loading) keeps the pager in step with captures and deletes.
    private val position = combine(observeGalleryMedia(), currentId) { items, id ->
        Position(items, items.firstOrNull { it.id.rawValue == id })
    }.onEach { (items, current) ->
        if (current != null) {
            lastIndex = items.indexOf(current)
            currentWasShown = true
        } else if (currentWasShown && items.isNotEmpty()) {
            // The item on screen was removed (here or elsewhere): show its neighbour instead.
            currentId.value = items[lastIndex.coerceAtMost(items.lastIndex)].id.rawValue
        }
    }.filter { (items, current) ->
        // Skip the transient state while a removed item is being replaced by its neighbour,
        // so the viewer never flashes "no longer available".
        current != null || items.isEmpty() || !currentWasShown
    }

    private val item = position.map { it.current }.distinctUntilChanged()

    // Re-resolved per MIME type; quick targets that can't take this file are never offered.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val quickTargets = item
        .map { it?.mimeType }
        .distinctUntilChanged()
        .mapLatest { mime -> if (mime == null) emptyList() else getQuickShareTargets(mime) }
        .onStart { emit(emptyList()) }

    val uiState: StateFlow<MediaViewerUiState> = combine(
        position,
        deletion,
        quickTargets,
        shareFailed,
    ) { position, deletion, targets, shareFailed ->
        val item = position.current
        when {
            deletion.deleted -> MediaViewerUiState.Deleted
            item == null -> MediaViewerUiState.Missing
            else -> MediaViewerUiState.Ready(
                item = item,
                items = position.items,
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
            is MediaViewerAction.ShowItem -> {
                deletion.update { it.copy(confirmVisible = false) }
                currentId.value = action.id.rawValue
            }
            is MediaViewerAction.Share -> viewModelScope.launch {
                val result = shareMedia(MediaId(currentId.value), action.target)
                if (result is ShareLaunchResult.Failed) shareFailed.value = true
            }
            MediaViewerAction.ShareErrorShown -> shareFailed.value = false
        }
    }

    private suspend fun delete() {
        if (deletion.value.inProgress) return
        deletion.update { it.copy(inProgress = true, error = null) }
        // With other items left the viewer stays open and shows the neighbour; deleting the
        // last item closes it.
        val othersRemain = (uiState.value as? MediaViewerUiState.Ready)?.items.orEmpty().size > 1
        val result = mediaRepository.deleteMedia(MediaId(currentId.value))
        deletion.update {
            when (result) {
                MediaDeleteResult.Deleted, MediaDeleteResult.NotFound ->
                    it.copy(inProgress = false, deleted = !othersRemain)
                MediaDeleteResult.NotPermitted -> it.copy(inProgress = false, error = DeleteError.NotPermitted)
                MediaDeleteResult.Failed -> it.copy(inProgress = false, error = DeleteError.Failed)
            }
        }
    }

    private companion object {
        const val KEY_CURRENT_ITEM = "viewer_current_item"
    }
}
