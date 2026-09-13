package com.civdevops.petcam.feature.camera

import com.civdevops.petcam.core.model.PetSoundId
import com.civdevops.petcam.core.model.audio.PetSound
import com.civdevops.petcam.core.model.audio.PetSoundCategories

internal class SoundArtworkResolver(
    private val overrides: Map<PetSoundId, SoundArtwork> = emptyMap()
) {
    fun resolve(sound: PetSound): SoundArtwork {
        overrides[sound.id]?.let { return it }

        val icon = when (sound.category) {
            PetSoundCategories.Dogs -> SoundIconKey.DOG
            PetSoundCategories.Cats -> SoundIconKey.CAT
            PetSoundCategories.Whistles -> SoundIconKey.WHISTLE
            PetSoundCategories.Toys -> SoundIconKey.TOY
            else -> SoundIconKey.MUSIC
        }

        return SoundArtwork.Icon(icon)
    }
}