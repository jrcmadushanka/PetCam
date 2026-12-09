package com.civdevops.petcam.domain.usecase.media

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.testing.FakeMediaRepository
import com.civdevops.petcam.core.testing.FakeSettingsRepository
import com.civdevops.petcam.domain.media.MediaFilter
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
    private val foreign = MediaItem.Photo(MediaId("content://media/3"), createdAtEpochMillis = 3_000)

    @Test
    fun `app-only setting queries app media newest first`() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(old, new), otherMedia = listOf(foreign))
        val useCase = ObserveGalleryMediaUseCase(FakeSettingsRepository(), media)

        assertEquals(listOf<MediaItem>(new, old), useCase().first())
        assertEquals(listOf(MediaFilter.APP_ONLY), media.requestedFilters)
    }

    @Test
    fun `turning off app-only re-queries all media`() = runTest {
        val settings = FakeSettingsRepository()
        val media = FakeMediaRepository(appMedia = listOf(old), otherMedia = listOf(foreign))
        val useCase = ObserveGalleryMediaUseCase(settings, media)
        val emissions = mutableListOf<List<MediaItem>>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { useCase().take(2).toList(emissions) }

        settings.updateExperienceSettings(settings.settings.value.experience.copy(showOnlyAppMedia = false))
        job.join()

        assertEquals(listOf(listOf<MediaItem>(old), listOf<MediaItem>(foreign, old)), emissions)
        assertEquals(listOf(MediaFilter.APP_ONLY, MediaFilter.ALL), media.requestedFilters)
    }

    @Test
    fun `unrelated settings changes do not re-query media`() = runTest {
        val settings = FakeSettingsRepository()
        val media = FakeMediaRepository(appMedia = listOf(old))
        val useCase = ObserveGalleryMediaUseCase(settings, media)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { useCase().collect {} }

        settings.updateExperienceSettings(settings.settings.value.experience.copy(hapticsEnabled = false))
        job.cancel()

        assertEquals(listOf(MediaFilter.APP_ONLY), media.requestedFilters)
    }
}
