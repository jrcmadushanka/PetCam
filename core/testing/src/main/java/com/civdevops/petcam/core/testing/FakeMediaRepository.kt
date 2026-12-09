package com.civdevops.petcam.core.testing

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaFilter
import com.civdevops.petcam.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory media store. Items in the app list are visible to both filters; other media only
 * to [MediaFilter.ALL]. Set [failure] to make observation throw, [deleteResult] to force a
 * delete outcome.
 */
class FakeMediaRepository(
    appMedia: List<MediaItem> = emptyList(),
    otherMedia: List<MediaItem> = emptyList(),
) : MediaRepository {
    private val app = MutableStateFlow(appMedia)
    private val other = MutableStateFlow(otherMedia)
    val requestedFilters = mutableListOf<MediaFilter>()
    val deleted = mutableListOf<MediaId>()
    var failure: Throwable? = null
    var deleteResult: MediaDeleteResult? = null

    fun setAppMedia(items: List<MediaItem>) {
        app.value = items
    }

    override fun observeMedia(filter: MediaFilter): Flow<List<MediaItem>> {
        requestedFilters += filter
        failure?.let { error -> return flow { throw error } }
        return when (filter) {
            MediaFilter.APP_ONLY -> app
            MediaFilter.ALL -> app.map { it + other.value }
        }
    }

    override suspend fun getMedia(id: MediaId): MediaItem? =
        (app.value + other.value).firstOrNull { it.id == id }

    override suspend fun deleteMedia(id: MediaId): MediaDeleteResult {
        deleteResult?.let { return it }
        if (app.value.none { it.id == id }) return MediaDeleteResult.NotFound
        deleted += id
        app.update { items -> items.filterNot { it.id == id } }
        return MediaDeleteResult.Deleted
    }
}
