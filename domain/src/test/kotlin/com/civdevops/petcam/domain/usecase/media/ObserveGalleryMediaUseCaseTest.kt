package com.civdevops.petcam.domain.usecase.media

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.testing.FakeMediaRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ObserveGalleryMediaUseCaseTest {
    private val old = MediaItem.Photo(MediaId("content://media/1"), createdAtEpochMillis = 1_000)
    private val new = MediaItem.Video(MediaId("content://media/2"), createdAtEpochMillis = 2_000, durationMillis = 3_000)
    private val sameTimeA = MediaItem.Photo(MediaId("content://media/3"), createdAtEpochMillis = 5_000)
    private val sameTimeB = MediaItem.Photo(MediaId("content://media/4"), createdAtEpochMillis = 5_000)

    @Test
    fun `media is listed newest first`() = runTest {
        val useCase = ObserveGalleryMediaUseCase(FakeMediaRepository(appMedia = listOf(old, new)))
        assertEquals(listOf<MediaItem>(new, old), useCase().first())
    }

    @Test
    fun `equal timestamps have a stable order`() = runTest {
        val useCase = ObserveGalleryMediaUseCase(FakeMediaRepository(appMedia = listOf(sameTimeB, sameTimeA)))
        assertEquals(listOf<MediaItem>(sameTimeA, sameTimeB), useCase().first())
    }

    @Test
    fun `changes are re-emitted`() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(old))
        val emissions = mutableListOf<List<MediaItem>>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            ObserveGalleryMediaUseCase(media)().take(2).toList(emissions)
        }

        media.setAppMedia(listOf(old, new))
        job.join()

        assertEquals(listOf(listOf<MediaItem>(old), listOf<MediaItem>(new, old)), emissions)
    }
}
