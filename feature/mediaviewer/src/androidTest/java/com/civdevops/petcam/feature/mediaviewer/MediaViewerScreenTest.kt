package com.civdevops.petcam.feature.mediaviewer

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.platform.app.InstrumentationRegistry
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.media.MediaOrigin
import com.civdevops.petcam.core.model.share.QuickShareTarget
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MediaViewerScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val photo = MediaItem.Photo(MediaId("content://media/external/images/media/1"), 1_000)
    private val video = MediaItem.Video(MediaId("content://media/external/video/media/2"), 2_000, 4_000)

    private fun show(
        state: MediaViewerUiState,
        onAction: (MediaViewerAction) -> Unit = {},
        onBack: () -> Unit = {},
    ) {
        rule.setContent {
            PetCamTheme {
                MediaViewerScreen(
                    uiState = state,
                    onBack = onBack,
                    onAction = onAction,
                    videoContent = { Box(Modifier.testTag("fake_video")) },
                )
            }
        }
    }

    private fun string(id: Int) = context.getString(id)

    @Test
    fun photoShowsZoomableImageAndShareOpensSharesheetWithoutQuickTargets() {
        val actions = mutableListOf<MediaViewerAction>()
        show(MediaViewerUiState.Ready(photo), onAction = { actions += it })

        rule.onNodeWithTag(VIEWER_PHOTO_TAG).assertIsDisplayed()
        rule.onNodeWithContentDescription(string(R.string.viewer_share)).performClick()
        rule.onNodeWithContentDescription(string(R.string.viewer_delete)).performClick()

        assertEquals(listOf(MediaViewerAction.Share(null), MediaViewerAction.Delete), actions)
    }

    @Test
    fun quickTargetsAppearInShareMenuWithSharesheetFallback() {
        val actions = mutableListOf<MediaViewerAction>()
        show(
            MediaViewerUiState.Ready(photo, quickShareTargets = listOf(QuickShareTarget.INSTAGRAM)),
            onAction = { actions += it },
        )

        rule.onNodeWithContentDescription(string(R.string.viewer_share)).performClick()
        rule.onNodeWithText(context.getString(R.string.viewer_share_to, "Instagram")).performClick()
        rule.onNodeWithContentDescription(string(R.string.viewer_share)).performClick()
        rule.onNodeWithText(string(R.string.viewer_share_more)).performClick()

        assertEquals(
            listOf(MediaViewerAction.Share(QuickShareTarget.INSTAGRAM), MediaViewerAction.Share(null)),
            actions,
        )
    }

    @Test
    fun videoUsesThePlayer() {
        show(MediaViewerUiState.Ready(video))

        rule.onNodeWithTag(VIEWER_VIDEO_TAG).assertIsDisplayed()
        rule.onNodeWithTag("fake_video").assertExists()
    }

    @Test
    fun shareFailureShowsMessageOnce() {
        val actions = mutableListOf<MediaViewerAction>()
        show(MediaViewerUiState.Ready(photo, shareFailed = true), onAction = { actions += it })

        rule.onNodeWithText(string(R.string.viewer_share_failed)).assertIsDisplayed()
        rule.waitUntil(10_000) { MediaViewerAction.ShareErrorShown in actions }
    }

    @Test
    fun confirmationDialogConfirmsAndCancels() {
        val actions = mutableListOf<MediaViewerAction>()
        show(MediaViewerUiState.Ready(video, confirmDeleteVisible = true), onAction = { actions += it })

        rule.onNodeWithText(string(R.string.viewer_delete_video_title)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.viewer_delete_cancel)).performClick()
        rule.onNodeWithText(string(R.string.viewer_delete_confirm)).performClick()

        assertEquals(listOf(MediaViewerAction.DismissDelete, MediaViewerAction.ConfirmDelete), actions)
    }

    @Test
    fun refusedDeleteShowsMessageOnce() {
        val actions = mutableListOf<MediaViewerAction>()
        show(MediaViewerUiState.Ready(photo, deleteError = DeleteError.NotPermitted), onAction = { actions += it })

        rule.onNodeWithText(string(R.string.viewer_delete_not_permitted)).assertIsDisplayed()
        rule.waitUntil(10_000) { MediaViewerAction.DeleteErrorShown in actions }
    }

    @Test
    fun missingItemOffersWayBack() {
        var back = 0
        show(MediaViewerUiState.Missing, onBack = { back++ })

        rule.onNodeWithTag(VIEWER_MISSING_TAG).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.viewer_missing_back)).performClick()

        assertEquals(1, back)
    }

    @Test
    fun swipingToTheNextItemReportsIt() {
        val actions = mutableListOf<MediaViewerAction>()
        show(MediaViewerUiState.Ready(photo, items = listOf(photo, video)), onAction = { actions += it })

        rule.onNodeWithText("1 / 2").assertIsDisplayed()
        rule.onNodeWithTag(VIEWER_PAGER_TAG).performTouchInput { swipeLeft() }
        rule.waitForIdle()

        assertEquals(listOf<MediaViewerAction>(MediaViewerAction.ShowItem(video.id)), actions)
    }

    @Test
    fun singleItemShowsNoPositionIndicator() {
        show(MediaViewerUiState.Ready(photo))

        rule.onNodeWithTag(VIEWER_POSITION_TAG).assertDoesNotExist()
    }

    @Test
    fun addedItemIsRemovedFromPetCamNotDeleted() {
        val actions = mutableListOf<MediaViewerAction>()
        val added = photo.copy(origin = MediaOrigin.IMPORTED)
        show(MediaViewerUiState.Ready(added, confirmDeleteVisible = true), onAction = { actions += it })

        rule.onNodeWithText(string(R.string.viewer_remove_title)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.viewer_remove_body)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.viewer_remove_confirm)).performClick()

        assertEquals(listOf<MediaViewerAction>(MediaViewerAction.ConfirmDelete), actions)
    }

    @Test
    fun addedItemOffersRemoveInsteadOfDelete() {
        show(MediaViewerUiState.Ready(photo.copy(origin = MediaOrigin.IMPORTED)))

        rule.onNodeWithContentDescription(string(R.string.viewer_remove)).assertIsDisplayed()
        rule.onNodeWithContentDescription(string(R.string.viewer_delete)).assertDoesNotExist()
    }
}
