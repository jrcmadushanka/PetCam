package com.civdevops.petcam.feature.gallery

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.media.MediaOrigin
import com.civdevops.petcam.core.testing.FakeMediaRepository
import com.civdevops.petcam.core.testing.MainDispatcherRule
import com.civdevops.petcam.domain.usecase.media.ImportMediaUseCase
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val photo = MediaItem.Photo(MediaId("content://media/external/images/media/1"), createdAtEpochMillis = 1_000)
    private val video = MediaItem.Video(MediaId("content://media/external/video/media/2"), 2_000, durationMillis = 5_000)

    private val picked = MediaItem.Photo(MediaId("content://media/picker/0/com.android.providers.media.photopicker/media/9"), 500)

    private fun viewModel(media: FakeMediaRepository) =
        GalleryViewModel(ObserveGalleryMediaUseCase(media), ImportMediaUseCase(media))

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
    fun pickedItemsJoinTheGalleryAndConfirmOnce() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo), pickable = listOf(picked))
        val vm = viewModel(media)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        vm.onAction(GalleryAction.Import(listOf(picked.id)))

        assertEquals(GalleryImportState(notice = GalleryNotice.Added(1)), vm.importState.value)
        assertEquals(
            GalleryUiState.Content(listOf(photo, picked.copy(origin = MediaOrigin.IMPORTED))),
            vm.uiState.value,
        )
        vm.onAction(GalleryAction.NoticeShown)
        assertNull(vm.importState.value.notice)
    }

    @Test
    fun pickingSomethingAlreadyShownSaysSo() = runTest {
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo), pickable = listOf(photo)))

        vm.onAction(GalleryAction.Import(listOf(photo.id)))

        assertEquals(GalleryNotice.AlreadyAdded, vm.importState.value.notice)
    }

    @Test
    fun partlyUnreadablePickReportsBoth() = runTest {
        val vm = viewModel(FakeMediaRepository(pickable = listOf(picked)))

        vm.onAction(GalleryAction.Import(listOf(picked.id, MediaId("content://gone/1"))))

        assertEquals(GalleryNotice.Added(count = 1, failed = 1), vm.importState.value.notice)
    }

    @Test
    fun nothingReadableIsAFailure() = runTest {
        val vm = viewModel(FakeMediaRepository())

        vm.onAction(GalleryAction.Import(listOf(MediaId("content://gone/1"))))

        assertEquals(GalleryNotice.AddFailed, vm.importState.value.notice)
    }

    @Test
    fun backingOutOfThePickerDoesNothing() = runTest {
        val vm = viewModel(FakeMediaRepository())

        vm.onAction(GalleryAction.Import(emptyList()))

        assertEquals(GalleryImportState(), vm.importState.value)
    }
}
