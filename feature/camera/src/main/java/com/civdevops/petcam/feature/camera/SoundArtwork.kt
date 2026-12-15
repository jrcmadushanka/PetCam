package com.civdevops.petcam.feature.camera

internal enum class SoundIconKey {
    DOG, CAT, WHISTLE, TOY, MUSIC, BIRD, BELL, FOOTSTEPS, WIND,
    MOON, VOICE, KEY, DOOR, TREAT, BALL, CLICKER, FOOD, TREE, RODENT
}

internal sealed interface SoundArtwork {
    data class Icon(val key: SoundIconKey) : SoundArtwork

    data class Drawable(val resourceId: Int) : SoundArtwork {
        init {
            require(resourceId > 0) {
                "Sound artwork must reference a valid drawable resource."
            }
        }
    }
}