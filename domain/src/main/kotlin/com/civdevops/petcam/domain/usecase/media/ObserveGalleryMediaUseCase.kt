package com.civdevops.petcam.domain.usecase.media

import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Pet Cam's own media, newest first. Repository change notifications keep the list fresh after
 * capture and delete.
 */
class ObserveGalleryMediaUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
) {
    operator fun invoke(): Flow<List<MediaItem>> =
        mediaRepository.observeMedia().map { items ->
            items.sortedWith(
                compareByDescending<MediaItem> { it.createdAtEpochMillis }.thenBy { it.id.rawValue },
            )
        }
}
