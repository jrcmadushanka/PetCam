package com.civdevops.petcam.domain.usecase.media

import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaFilter
import com.civdevops.petcam.domain.repository.MediaRepository
import com.civdevops.petcam.domain.repository.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Gallery media, newest first, honouring the "show only app media" setting. Switching the
 * setting re-queries immediately; repository change notifications keep the list fresh after
 * capture and delete.
 */
class ObserveGalleryMediaUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val mediaRepository: MediaRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<List<MediaItem>> =
        settingsRepository.observeSettings()
            .map { if (it.experience.showOnlyAppMedia) MediaFilter.APP_ONLY else MediaFilter.ALL }
            .distinctUntilChanged()
            .flatMapLatest { filter -> mediaRepository.observeMedia(filter) }
            .map { items ->
                items.sortedWith(
                    compareByDescending<MediaItem> { it.createdAtEpochMillis }.thenBy { it.id.rawValue },
                )
            }
}
