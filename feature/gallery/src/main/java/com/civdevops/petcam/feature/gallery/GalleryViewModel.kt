package com.civdevops.petcam.feature.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class GalleryViewModel @Inject constructor(
    observeGalleryMedia: ObserveGalleryMediaUseCase,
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

    fun onAction(action: GalleryAction) {
        when (action) {
            GalleryAction.Retry -> attempts.update { it + 1 }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
