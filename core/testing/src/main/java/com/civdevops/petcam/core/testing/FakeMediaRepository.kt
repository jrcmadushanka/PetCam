package com.civdevops.petcam.core.testing

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/**
 * In-memory store of Pet Cam's media. Set [failure] to make observation throw, [deleteResult]
 * to force a delete outcome.
 */
class FakeMediaRepository(
    appMedia: List<MediaItem> = emptyList(),
) : MediaRepository {
    private val app = MutableStateFlow(appMedia)
    val deleted = mutableListOf<MediaId>()
    var failure: Throwable? = null
    var deleteResult: MediaDeleteResult? = null

    fun setAppMedia(items: List<MediaItem>) {
        app.value = items
    }

    override fun observeMedia(): Flow<List<MediaItem>> {
        failure?.let { error -> return flow { throw error } }
        return app
    }

    override suspend fun getMedia(id: MediaId): MediaItem? = app.value.firstOrNull { it.id == id }

    override suspend fun deleteMedia(id: MediaId): MediaDeleteResult {
        deleteResult?.let { return it }
        if (app.value.none { it.id == id }) return MediaDeleteResult.NotFound
        deleted += id
        app.update { items -> items.filterNot { it.id == id } }
        return MediaDeleteResult.Deleted
    }
}
