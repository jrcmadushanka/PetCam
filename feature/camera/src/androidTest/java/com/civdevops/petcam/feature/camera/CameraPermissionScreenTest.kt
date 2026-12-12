package com.civdevops.petcam.feature.camera

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CameraPermissionScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val events = mutableListOf<String>()

    private fun show(status: CameraPreviewStatus) {
        rule.setContent {
            PetCamTheme {
                CameraPreviewScreenContent(
                    previewStatus = status,
                    uiState = CameraUiState(),
                    onAction = {},
                    onRequestCameraPermission = { events += "request" },
                    onRetry = {},
                    previewContent = {},
                    canCapturePhoto = true,
                    onRequestCapturePermission = {},
                    onOpenSettings = {},
                    onOpenAppSettings = { events += "settings" },
                )
            }
        }
    }

    @Test
    fun firstRequestExplainsAndAsks() {
        show(CameraPreviewStatus.PERMISSION_REQUIRED)

        rule.onNodeWithText(context.getString(R.string.camera_permission_title)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.camera_permission_allow)).performClick()

        assertEquals(listOf("request"), events)
    }

    @Test
    fun blockedPermissionOffersSettingsAndStillAllowsAskingAgain() {
        show(CameraPreviewStatus.PERMISSION_BLOCKED)

        rule.onNodeWithText(context.getString(R.string.camera_permission_blocked_title)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.camera_permission_open_settings)).performClick()
        rule.onNodeWithText(context.getString(R.string.camera_permission_ask_again)).performClick()

        assertEquals(listOf("settings", "request"), events)
    }
}
