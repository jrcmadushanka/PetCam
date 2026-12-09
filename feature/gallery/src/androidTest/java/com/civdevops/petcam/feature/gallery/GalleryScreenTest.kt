package com.civdevops.petcam.feature.gallery

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GalleryScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val photo = MediaItem.Photo(MediaId("content://media/external/images/media/1"), 1_000)
    private val video = MediaItem.Video(MediaId("content://media/external/video/media/2"), 2_000, durationMillis = 65_000)

    private fun show(state: GalleryUiState, onOpen: (MediaId) -> Unit = {}, onAction: (GalleryAction) -> Unit = {}, onBack: () -> Unit = {}) {
        rule.setContent { PetCamTheme { GalleryScreen(state, onBack, onOpen, onAction) } }
    }

    @Test
    fun contentShowsEveryItemWithVideoDurationBadge() {
        show(GalleryUiState.Content(listOf(video, photo)))

        rule.onNodeWithTag(GALLERY_GRID_TAG).assertIsDisplayed()
        rule.onAllNodesWithContentDescription("Photo,", substring = true).assertCountEquals(1)
        rule.onAllNodesWithContentDescription("Video, 1:05 long", substring = true).assertCountEquals(1)
        rule.onAllNodesWithText("1:05", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun tappingATileOpensThatMedia() {
        val opened = mutableListOf<MediaId>()
        show(GalleryUiState.Content(listOf(video, photo)), onOpen = { opened += it })

        rule.onNodeWithContentDescription("Video, 1:05 long", substring = true).performClick()

        assertEquals(listOf(video.id), opened)
    }

    @Test
    fun emptyStateExplainsWhatToDo() {
        show(GalleryUiState.Empty)

        rule.onNodeWithTag(GALLERY_EMPTY_TAG).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.gallery_empty_title)).assertIsDisplayed()
    }

    @Test
    fun errorStateRetries() {
        val actions = mutableListOf<GalleryAction>()
        show(GalleryUiState.Error, onAction = { actions += it })

        rule.onNodeWithTag(GALLERY_ERROR_TAG).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.gallery_retry)).performClick()

        assertEquals(listOf<GalleryAction>(GalleryAction.Retry), actions)
    }

    @Test
    fun loadingStateIsAnnounced() {
        show(GalleryUiState.Loading)

        rule.onNodeWithContentDescription(context.getString(R.string.gallery_loading)).assertIsDisplayed()
    }

    @Test
    fun backReturnsToCamera() {
        var back = 0
        show(GalleryUiState.Empty, onBack = { back++ })

        rule.onNodeWithContentDescription(context.getString(R.string.gallery_back)).performClick()

        assertEquals(1, back)
    }

    @Test
    fun latestMediaButtonOpensGallery() {
        var opened = 0
        rule.setContent { PetCamTheme { LatestMediaButton(latest = null, onOpenGallery = { opened++ }) } }

        rule.onNodeWithContentDescription(context.getString(R.string.gallery_open_gallery)).performClick()

        assertEquals(1, opened)
    }
}
