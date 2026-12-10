package com.civdevops.petcam.feature.gallery

import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import org.junit.Rule
import org.junit.Test

/** Accessibility Test Framework checks for every gallery state. */
class GalleryAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    private fun check(state: GalleryUiState) {
        rule.enableAccessibilityChecks()
        rule.setContent { PetCamTheme { GalleryScreen(state, {}, {}, {}) } }
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun content() = check(
        GalleryUiState.Content(
            listOf(
                MediaItem.Video(MediaId("content://media/external/video/media/2"), 2_000, 65_000),
                MediaItem.Photo(MediaId("content://media/external/images/media/1"), 1_000),
            ),
        ),
    )

    @Test
    fun empty() = check(GalleryUiState.Empty)

    @Test
    fun error() = check(GalleryUiState.Error)

    @Test
    fun latestMediaButton() {
        rule.enableAccessibilityChecks()
        rule.setContent { PetCamTheme { LatestMediaButton(latest = null, onOpenGallery = {}) } }
        rule.onRoot().tryPerformAccessibilityChecks()
    }
}
