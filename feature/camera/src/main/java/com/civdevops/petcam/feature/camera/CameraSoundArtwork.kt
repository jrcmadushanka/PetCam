package com.civdevops.petcam.feature.camera

import com.civdevops.petcam.core.model.PetSoundId

/**
 * One explicit, stable artwork registry shared by the spine, tray and selected-sound strip.
 * Sounds with an obvious visual get their own icon; the rest use their category icon.
 */
internal object CameraSoundArtwork {
    /** Bundled starter-pack asset key -> icon. Keys must match files in data/audio res/raw. */
    internal val starterIcons: Map<String, SoundIconKey> = mapOf(
        "dog_howl" to SoundIconKey.MOON,
        "cat_pspsps" to SoundIconKey.VOICE,
        "toy_jingle_bell" to SoundIconKey.BELL,
        "toy_tennis_ball" to SoundIconKey.BALL,
        "toy_clicker" to SoundIconKey.CLICKER,
        "other_bird_chirp" to SoundIconKey.BIRD,
        "other_duck_quack" to SoundIconKey.BIRD,
        "other_doorbell" to SoundIconKey.BELL,
        "other_door_knock" to SoundIconKey.DOOR,
        "other_keys_jingle" to SoundIconKey.KEY,
        "other_treat_bag" to SoundIconKey.TREAT,
        "other_can_opening" to SoundIconKey.FOOD,
        "other_squirrel_chirp" to SoundIconKey.TREE,
        "other_mouse_squeak" to SoundIconKey.RODENT,
    )

    val resolver = SoundArtworkResolver(
        overrides = starterIcons.entries.associate { (assetKey, icon) ->
            PetSoundId("starter:$assetKey") to SoundArtwork.Icon(icon)
        }
    )
}
