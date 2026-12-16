package com.civdevops.petcam.core.testing

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.media.MediaOrigin
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaImportResult
import com.civdevops.petcam.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/**
 * In-memory gallery. [pickable] are the items the "photo picker" can return; importing one adds
 * it with [MediaOrigin.IMPORTED]. Set [failure] to make observation throw, [deleteResult] to
 * force a delete outcome.
 */
class FakeMediaRepository(
    appMedia: List<MediaItem> = emptyList(),
    private val pickable: List<MediaItem> = emptyList(),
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

    override suspend fun importMedia(ids: List<MediaId>): MediaImportResult {
        var added = 0
        var already = 0
        var failed = 0
        for (id in ids.distinct()) {
            val source = pickable.firstOrNull { it.id == id }
            when {
                app.value.any { it.id == id } -> already++
                source == null -> failed++
                else -> {
                    app.update { it + source.asImported() }
                    added++
                }
            }
        }
        return MediaImportResult(added, already, failed)
    }

    override suspend fun deleteMedia(id: MediaId): MediaDeleteResult {
        deleteResult?.let { return it }
        if (app.value.none { it.id == id }) return MediaDeleteResult.NotFound
        deleted += id
        app.update { items -> items.filterNot { it.id == id } }
        return MediaDeleteResult.Deleted
    }

    private fun MediaItem.asImported(): MediaItem = when (this) {
        is MediaItem.Photo -> copy(origin = MediaOrigin.IMPORTED)
        is MediaItem.Video -> copy(origin = MediaOrigin.IMPORTED)
    }
}
