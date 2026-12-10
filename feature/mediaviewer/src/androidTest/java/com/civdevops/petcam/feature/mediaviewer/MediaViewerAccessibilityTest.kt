package com.civdevops.petcam.feature.mediaviewer

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget
import org.junit.Rule
import org.junit.Test

/** Accessibility Test Framework checks for the viewer's states. */
class MediaViewerAccessibilityTest {
    @get:Rule
    val rule = createComposeRule()

    private fun check(state: MediaViewerUiState) {
        rule.enableAccessibilityChecks()
        rule.setContent {
            PetCamTheme { MediaViewerScreen(state, onBack = {}, onAction = {}, videoContent = { Box {} }) }
        }
        rule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun photo() = check(
        MediaViewerUiState.Ready(
            MediaItem.Photo(MediaId("content://media/external/images/media/1"), 1_000),
            quickShareTargets = listOf(QuickShareTarget.INSTAGRAM),
        ),
    )

    @Test
    fun deleteConfirmation() = check(
        MediaViewerUiState.Ready(
            MediaItem.Video(MediaId("content://media/external/video/media/2"), 2_000, 4_000),
            confirmDeleteVisible = true,
        ),
    )

    @Test
    fun missing() = check(MediaViewerUiState.Missing)
}
