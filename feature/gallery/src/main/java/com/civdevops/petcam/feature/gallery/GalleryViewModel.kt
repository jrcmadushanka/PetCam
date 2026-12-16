package com.civdevops.petcam.feature.gallery

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaImportResult
import com.civdevops.petcam.domain.usecase.media.ImportMediaUseCase
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GalleryViewModel @Inject constructor(
    observeGalleryMedia: ObserveGalleryMediaUseCase,
    private val importMedia: ImportMediaUseCase,
) : ViewModel() {

    private val attempts = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<GalleryUiState> = attempts
        .flatMapLatest {
            observeGalleryMedia()
                .map<List<MediaItem>, GalleryUiState> { items ->
                    if (items.isEmpty()) GalleryUiState.Empty else GalleryUiState.Content(items)
                }
                .onStart { emit(GalleryUiState.Loading) }
                .catch { emit(GalleryUiState.Error) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), GalleryUiState.Loading)

    private val _importState = MutableStateFlow(GalleryImportState())
    val importState: StateFlow<GalleryImportState> = _importState.asStateFlow()

    fun onAction(action: GalleryAction) {
        when (action) {
            GalleryAction.Retry -> attempts.update { it + 1 }
            is GalleryAction.Import -> if (action.ids.isNotEmpty()) import(action)
            GalleryAction.PickerUnavailable -> _importState.update { it.copy(notice = GalleryNotice.PickerUnavailable) }
            GalleryAction.NoticeShown -> _importState.update { it.copy(notice = null) }
        }
    }

    private fun import(action: GalleryAction.Import) {
        _importState.update { it.copy(importing = true, notice = null) }
        viewModelScope.launch {
            val notice = try {
                importMedia(action.ids).toNotice()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Adding picked media failed", error)
                GalleryNotice.AddFailed
            }
            _importState.value = GalleryImportState(importing = false, notice = notice)
        }
    }

    private fun MediaImportResult.toNotice(): GalleryNotice = when {
        limitReached -> GalleryNotice.LimitReached
        added > 0 -> GalleryNotice.Added(added, failed)
        failed > 0 -> GalleryNotice.AddFailed
        else -> GalleryNotice.AlreadyAdded
    }

    private companion object {
        const val TAG = "GalleryViewModel"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
