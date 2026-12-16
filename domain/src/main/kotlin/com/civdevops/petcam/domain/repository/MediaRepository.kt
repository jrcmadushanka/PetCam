package com.civdevops.petcam.domain.repository

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaImportResult
import kotlinx.coroutines.flow.Flow

interface MediaRepository {

    /**
     * Emits the gallery, Pet Cam's own captures plus items the user added from their photos,
     * and again whenever it changes.
     */
    fun observeMedia(): Flow<List<MediaItem>>

    /** Adds items picked with the system photo picker; access is kept across restarts. */
    suspend fun importMedia(
        ids: List<MediaId>,
    ): MediaImportResult

    suspend fun getMedia(
        id: MediaId,
    ): MediaItem?

    /** Deletes a captured item; an imported item is only removed from the gallery. */
    suspend fun deleteMedia(
        id: MediaId,
    ): MediaDeleteResult
}