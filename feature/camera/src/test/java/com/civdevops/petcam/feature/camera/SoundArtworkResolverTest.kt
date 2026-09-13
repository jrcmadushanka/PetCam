package com.civdevops.petcam.feature.camera

import com.civdevops.petcam.core.model.PetSoundId
import com.civdevops.petcam.core.model.SoundPackId
import com.civdevops.petcam.core.model.audio.PetSound
import com.civdevops.petcam.core.model.audio.PetSoundCategories
import com.civdevops.petcam.core.model.audio.PetSoundCategory
import com.civdevops.petcam.core.model.audio.PetSoundSource
import org.junit.Assert.assertEquals
import org.junit.Test

class SoundArtworkResolverTest {
    @Test
    fun `explicit icon overrides category fallback`() {
        val sound = sound(PetSoundCategories.Dogs)
        val expected = SoundArtwork.Icon(SoundIconKey.BELL)
        val resolver = SoundArtworkResolver(mapOf(sound.id to expected))

        assertEquals(expected, resolver.resolve(sound))
    }

    @Test
    fun `explicit image overrides category fallback`() {
        val sound = sound(PetSoundCategories.Dogs)
        val expected = SoundArtwork.Drawable(123)
        val resolver = SoundArtworkResolver(mapOf(sound.id to expected))

        assertEquals(expected, resolver.resolve(sound))
    }

    @Test
    fun `known categories resolve to matching icons`() {
        val resolver = SoundArtworkResolver()
        val cases = mapOf(
            PetSoundCategories.Dogs to SoundIconKey.DOG,
            PetSoundCategories.Cats to SoundIconKey.CAT,
            PetSoundCategories.Whistles to SoundIconKey.WHISTLE,
            PetSoundCategories.Toys to SoundIconKey.TOY
        )

        cases.forEach { (category, icon) ->
            assertEquals(
                SoundArtwork.Icon(icon),
                resolver.resolve(sound(category))
            )
        }
    }

    @Test
    fun `unknown category resolves to default music icon`() {
        val result = SoundArtworkResolver().resolve(
            sound(PetSoundCategory("unknown"))
        )

        assertEquals(SoundArtwork.Icon(SoundIconKey.MUSIC), result)
    }

    @Test
    fun `renaming a sound does not change its assigned artwork`() {
        val sound = sound(PetSoundCategories.Dogs)
        val expected = SoundArtwork.Icon(SoundIconKey.BIRD)
        val resolver = SoundArtworkResolver(mapOf(sound.id to expected))

        assertEquals(expected, resolver.resolve(sound.copy(name = "Renamed")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid drawable reference is rejected`() {
        SoundArtwork.Drawable(0)
    }

    private fun sound(category: PetSoundCategory) = PetSound(
        id = PetSoundId("starter:test_01"),
        packId = SoundPackId("starter"),
        category = category,
        name = "Test sound",
        source = PetSoundSource.Bundled
    )
}