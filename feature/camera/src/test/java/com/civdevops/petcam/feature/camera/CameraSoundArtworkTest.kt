package com.civdevops.petcam.feature.camera

import com.civdevops.petcam.core.model.PetSoundId
import com.civdevops.petcam.core.model.SoundPackId
import com.civdevops.petcam.core.model.audio.PetSound
import com.civdevops.petcam.core.model.audio.PetSoundCategories
import com.civdevops.petcam.core.model.audio.PetSoundSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CameraSoundArtworkTest {

    /** Unit tests run from the module directory; the bundled sounds live in :data:audio. */
    private val bundledAssetKeys: Set<String> =
        File("../../data/audio/src/main/res/raw").listFiles().orEmpty()
            .map { it.nameWithoutExtension }
            .toSet()

    @Test
    fun everyIconOverrideMatchesABundledSound() {
        assertTrue("bundled sounds not found", bundledAssetKeys.isNotEmpty())
        val unknown = CameraSoundArtwork.starterIcons.keys - bundledAssetKeys
        assertEquals("overrides without a bundled sound", emptySet<String>(), unknown)
    }

    @Test
    fun overriddenSoundUsesItsOwnIconAndOthersFallBackToCategory() {
        val howl = sound("dog_howl")
        val bark = sound("dog_bark")

        assertEquals(SoundArtwork.Icon(SoundIconKey.MOON), CameraSoundArtwork.resolver.resolve(howl))
        assertEquals(SoundArtwork.Icon(SoundIconKey.DOG), CameraSoundArtwork.resolver.resolve(bark))
    }

    private fun sound(assetKey: String) = PetSound(
        id = PetSoundId("starter:$assetKey"),
        packId = SoundPackId("starter"),
        category = PetSoundCategories.Dogs,
        name = assetKey,
        source = PetSoundSource.Bundled,
    )
}
