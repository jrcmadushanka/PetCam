package com.civdevops.petcam.feature.gallery

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.testing.FakeMediaRepository
import com.civdevops.petcam.core.testing.FakeSettingsRepository
import com.civdevops.petcam.core.testing.MainDispatcherRule
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val photo = MediaItem.Photo(MediaId("content://media/external/images/media/1"), createdAtEpochMillis = 1_000)
    private val video = MediaItem.Video(MediaId("content://media/external/video/media/2"), 2_000, durationMillis = 5_000)

    private fun viewModel(media: FakeMediaRepository) =
        GalleryViewModel(ObserveGalleryMediaUseCase(FakeSettingsRepository(), media))

    @Test
    fun mediaIsShownNewestFirst() = runTest {
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo, video)))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(GalleryUiState.Content(listOf(video, photo)), vm.uiState.value)
    }

    @Test
    fun noMediaShowsEmptyState() = runTest {
        val vm = viewModel(FakeMediaRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        assertEquals(GalleryUiState.Empty, vm.uiState.value)
    }

    @Test
    fun captureAndDeleteRefreshTheGrid() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo))
        val vm = viewModel(media)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        media.setAppMedia(listOf(photo, video))
        assertEquals(GalleryUiState.Content(listOf(video, photo)), vm.uiState.value)

        media.deleteMedia(video.id)
        assertEquals(GalleryUiState.Content(listOf(photo)), vm.uiState.value)

        media.deleteMedia(photo.id)
        assertEquals(GalleryUiState.Empty, vm.uiState.value)
    }

    @Test
    fun readFailureShowsErrorAndRetryRecovers() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo)).apply { failure = IllegalStateException("boom") }
        val vm = viewModel(media)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(GalleryUiState.Error, vm.uiState.value)

        media.failure = null
        vm.onAction(GalleryAction.Retry)

        assertEquals(GalleryUiState.Content(listOf(photo)), vm.uiState.value)
    }

    @Test
    fun durationFormatting() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:05", formatDuration(5_400))
        assertEquals("12:03", formatDuration(723_000))
        assertEquals("1:00:01", formatDuration(3_601_000))
        assertEquals("0:00", formatDuration(-10))
    }
}
