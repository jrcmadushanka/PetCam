package com.civdevops.petcam.feature.mediaviewer

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.testing.FakeMediaRepository
import com.civdevops.petcam.core.testing.FakeSettingsRepository
import com.civdevops.petcam.core.testing.FakeShareRepository
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.domain.share.ShareFailure
import com.civdevops.petcam.domain.share.ShareLaunchResult
import com.civdevops.petcam.domain.usecase.share.GetQuickShareTargetsUseCase
import com.civdevops.petcam.domain.usecase.share.ResolveQuickShareTargetUseCase
import com.civdevops.petcam.domain.usecase.share.ShareMediaUseCase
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
import androidx.lifecycle.SavedStateHandle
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
        share: FakeShareRepository = FakeShareRepository(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): MediaViewerViewModel {
        val settings = FakeSettingsRepository(
            TestSettings.default.copy(experience = TestSettings.default.experience.copy(confirmDelete = confirmDelete)),
        )
        val vm = MediaViewerViewModel(
            id.rawValue,
            ObserveGalleryMediaUseCase(media),
            ObserveSettingsUseCase(settings),
            media,
            ShareMediaUseCase(media, share, ResolveQuickShareTargetUseCase(share)),
            GetQuickShareTargetsUseCase(settings, share),
            savedState,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test
    fun showsTheRequestedItem() = runTest {
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo, other)))
        // Gallery order is newest first, so the opened photo is the second page.
        assertEquals(MediaViewerUiState.Ready(photo, items = listOf(other, photo)), vm.uiState.value)
        assertEquals(1, (vm.uiState.value as MediaViewerUiState.Ready).index)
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

    @Test
    fun quickTargetsMatchTheItemMimeType() = runTest {
        val share = FakeShareRepository(availableByMime = mapOf("image/jpeg" to setOf(QuickShareTarget.INSTAGRAM)))
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo)), share = share)

        assertEquals(MediaViewerUiState.Ready(photo, quickShareTargets = listOf(QuickShareTarget.INSTAGRAM)), vm.uiState.value)
    }

    @Test
    fun shareWithoutTargetOpensSharesheet() = runTest {
        val share = FakeShareRepository()
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo)), share = share)

        vm.onAction(MediaViewerAction.Share(null))

        assertEquals(listOf<Pair<MediaItem, QuickShareTarget?>>(photo to null), share.launches)
        assertEquals(MediaViewerUiState.Ready(photo), vm.uiState.value)
    }

    @Test
    fun failedQuickTargetFallsBackToSharesheet() = runTest {
        val share = FakeShareRepository(
            availableByMime = mapOf("image/jpeg" to setOf(QuickShareTarget.WHATSAPP)),
            failingTargets = setOf(QuickShareTarget.WHATSAPP),
        )
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo)), share = share)

        vm.onAction(MediaViewerAction.Share(QuickShareTarget.WHATSAPP))

        assertEquals(
            listOf<Pair<MediaItem, QuickShareTarget?>>(photo to QuickShareTarget.WHATSAPP, photo to null),
            share.launches,
        )
    }

    @Test
    fun shareFailureIsReportedAndCleared() = runTest {
        val share = FakeShareRepository(sharesheetResult = ShareLaunchResult.Failed(ShareFailure.NO_SHARE_TARGET))
        val vm = viewModel(FakeMediaRepository(appMedia = listOf(photo)), share = share)

        vm.onAction(MediaViewerAction.Share(null))
        assertEquals(MediaViewerUiState.Ready(photo, shareFailed = true), vm.uiState.value)

        vm.onAction(MediaViewerAction.ShareErrorShown)
        assertEquals(MediaViewerUiState.Ready(photo), vm.uiState.value)
    }

    @Test
    fun swipingChangesTheCurrentItemAndActionsFollowIt() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo, other))
        val share = FakeShareRepository()
        val vm = viewModel(media, confirmDelete = false, share = share)

        vm.onAction(MediaViewerAction.ShowItem(other.id))
        assertEquals(MediaViewerUiState.Ready(other, items = listOf(other, photo)), vm.uiState.value)

        vm.onAction(MediaViewerAction.Share(null))
        vm.onAction(MediaViewerAction.Delete)
        assertEquals(listOf<Pair<MediaItem, QuickShareTarget?>>(other to null), share.launches)
        assertEquals(listOf(other.id), media.deleted)
    }

    @Test
    fun deletingWithOthersLeftShowsTheNeighbourInsteadOfClosing() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo, other))
        val vm = viewModel(media, confirmDelete = false, id = other.id)

        vm.onAction(MediaViewerAction.Delete)

        assertEquals(MediaViewerUiState.Ready(photo, items = listOf(photo)), vm.uiState.value)
    }

    @Test
    fun deletingTheLastPageMovesBackToThePreviousOne() = runTest {
        val newest = MediaItem.Photo(MediaId("content://media/external/images/media/9"), 3_000)
        val media = FakeMediaRepository(appMedia = listOf(photo, other, newest))
        val vm = viewModel(media, confirmDelete = false, id = photo.id) // oldest = last page

        vm.onAction(MediaViewerAction.Delete)

        assertEquals(MediaViewerUiState.Ready(other, items = listOf(newest, other)), vm.uiState.value)
    }

    @Test
    fun itemRemovedElsewhereShowsTheNeighbour() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo, other))
        val vm = viewModel(media, id = other.id)

        media.setAppMedia(listOf(photo))

        assertEquals(MediaViewerUiState.Ready(photo, items = listOf(photo)), vm.uiState.value)
    }

    @Test
    fun swipedToItemIsRestoredAfterProcessRecreation() = runTest {
        val media = FakeMediaRepository(appMedia = listOf(photo, other))
        val restored = SavedStateHandle(mapOf("viewer_current_item" to other.id.rawValue))

        val vm = viewModel(media, id = photo.id, savedState = restored)

        assertEquals(MediaViewerUiState.Ready(other, items = listOf(other, photo)), vm.uiState.value)
    }
}
