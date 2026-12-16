package com.civdevops.petcam.domain.usecase.media

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaImportResult
import com.civdevops.petcam.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ImportMediaUseCaseTest {
    private val repository = RecordingRepository()
    private val importMedia = ImportMediaUseCase(repository)

    @Test
    fun emptyPickDoesNotReachTheRepository() = runTest {
        assertEquals(MediaImportResult(0, 0, 0), importMedia(emptyList()))
        assertEquals(emptyList(), repository.imported)
    }

    @Test
    fun pickedIdsArePassedThrough() = runTest {
        val ids = listOf(MediaId("content://a/1"), MediaId("content://a/2"))

        assertEquals(MediaImportResult(2, 0, 0), importMedia(ids))
        assertEquals(listOf(ids), repository.imported)
    }

    private class RecordingRepository : MediaRepository {
        val imported = mutableListOf<List<MediaId>>()

        override fun observeMedia(): Flow<List<MediaItem>> = emptyFlow()

        override suspend fun importMedia(ids: List<MediaId>): MediaImportResult {
            imported += ids
            return MediaImportResult(ids.size, 0, 0)
        }

        override suspend fun getMedia(id: MediaId): MediaItem? = null

        override suspend fun deleteMedia(id: MediaId): MediaDeleteResult = MediaDeleteResult.NotFound
    }
}
