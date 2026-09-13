package com.civdevops.petcam.feature.camera

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.civdevops.petcam.core.designsystem.theme.PetCamTheme
import org.junit.Rule
import org.junit.Test

class SoundArtworkViewTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allIconKeysRender() {
        composeRule.setContent {
            PetCamTheme {
                Column {
                    SoundIconKey.entries.forEach { key ->
                        SoundArtworkView(
                            artwork = SoundArtwork.Icon(key),
                            modifier = Modifier.testTag("sound_icon_${key.name}"),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        SoundIconKey.entries.forEach { key ->
            composeRule.onNodeWithTag("sound_icon_${key.name}")
                .assertExists()
        }
    }

    @Test
    fun explicitDescriptionIsExposed() {
        composeRule.setContent {
            PetCamTheme {
                SoundArtworkView(
                    artwork = SoundArtwork.Icon(SoundIconKey.DOG),
                    contentDescription = "Dog attention sound"
                )
            }
        }

        composeRule.onNodeWithContentDescription("Dog attention sound")
            .assertIsDisplayed()
    }
}