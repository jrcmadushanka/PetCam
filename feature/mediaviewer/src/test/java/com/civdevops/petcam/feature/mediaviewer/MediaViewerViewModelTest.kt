package com.civdevops.petcam.feature.mediaviewer

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.testing.FakeMediaRepository
import com.civdevops.petcam.core.testing.FakeSettingsRepository
import com.civdevops.petcam.core.testing.MainDispatcherRule
import com.civdevops.petcam.core.testing.TestSettings
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.usecase.media.ObserveGalleryMediaUseCase
import com.civdevops.petcam.domain.usecase.settings.ObserveSettingsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MediaViewerViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val photo = MediaItem.Photo(MediaId("content://media/external/images/media/7"), 1_000)
    private val other = MediaItem.Photo(MediaId("content://media/external/images/media/8"), 2_000)

    private fun TestScope.viewModel(
        media: FakeMediaRepository,
        confirmDelete: Boolean = true,
        id: MediaId = photo.id,
    ): MediaViewerViewModel {
        val settings = FakeSettingsRepository(
            TestSettings.default.copy(experience = TestSettings.default.experience.copy(confirmDelete = confirmDelete)),
        )
        val vm = MediaViewerViewModel(
            id.rawValue,
            ObserveGalleryMediaUseCase(settings, media),
            ObserveSettingsUseCase(settings),
            media,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun showsTheRequestedItem() = runTest {
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo, other)))
        assertEquals(MediaViewerUiState.Ready(photo), vm.uiState.value)
    }

    @Test
    fun unknownItemIsMissing() = runTest {
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(other)))
        assertEquals(MediaViewerUiState.Missing, vm.uiState.value)
    }

    @Test
    fun itemDeletedElsewhereBecomesMissing() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo))
        val vm = viewModel(media)
        media.setAppMedia(emptyList())
        assertEquals(MediaViewerUiState.Missing, vm.uiState.value)
    }

    @Test
    fun deleteAsksForConfirmationWhenSettingIsOn() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo))
        val vm = viewModel(media, confirmDelete = true)

        vm.onAction(MediaViewerAction.Delete)
        assertEquals(MediaViewerUiState.Ready(photo, confirmDeleteVisible = true), vm.uiState.value)
        assertTrue(media.deleted.isEmpty())

        vm.onAction(MediaViewerAction.ConfirmDelete)
        assertEquals(listOf(photo.id), media.deleted)
        assertEquals(MediaViewerUiState.Deleted, vm.uiState.value)
    }

    @Test
    fun dismissingConfirmationKeepsTheItem() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo))
        val vm = viewModel(media, confirmDelete = true)

        vm.onAction(MediaViewerAction.Delete)
        vm.onAction(MediaViewerAction.DismissDelete)

        assertEquals(MediaViewerUiState.Ready(photo), vm.uiState.value)
        assertTrue(media.deleted.isEmpty())
    }

    @Test
    fun deleteIsImmediateWhenConfirmationIsOff() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo))
        val vm = viewModel(media, confirmDelete = false)

        vm.onAction(MediaViewerAction.Delete)

        assertEquals(listOf(photo.id), media.deleted)
        assertEquals(MediaViewerUiState.Deleted, vm.uiState.value)
    }

    @Test
    fun refusedDeleteKeepsItemAndReportsWhy() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo)).apply { deleteResult = MediaDeleteResult.NotPermitted }
        val vm = viewModel(media, confirmDelete = false)

        vm.onAction(MediaViewerAction.Delete)
        assertEquals(MediaViewerUiState.Ready(photo, deleteError = DeleteError.NotPermitted), vm.uiState.value)

        vm.onAction(MediaViewerAction.DeleteErrorShown)
        assertEquals(MediaViewerUiState.Ready(photo), vm.uiState.value)
    }

    @Test
    fun failedDeleteReportsFailure() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo)).apply { deleteResult = MediaDeleteResult.Failed }
        val vm = viewModel(media, confirmDelete = false)

        vm.onAction(MediaViewerAction.Delete)

        assertEquals(MediaViewerUiState.Ready(photo, deleteError = DeleteError.Failed), vm.uiState.value)
    }
}
