package com.civdevops.petcam.feature.camera

import com.civdevops.petcam.core.model.PetSoundId

/** One explicit, stable artwork registry shared by the spine and selected-sound strip. */
internal object CameraSoundArtwork {
    val resolver = SoundArtworkResolver(
        overrides = emptyMap<PetSoundId, SoundArtwork>()
    )
}
