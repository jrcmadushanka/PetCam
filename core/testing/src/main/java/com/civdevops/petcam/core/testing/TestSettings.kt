package com.civdevops.petcam.core.testing

import com.civdevops.petcam.core.model.audio.PetSoundCategories
import com.civdevops.petcam.core.model.camera.CameraLens
import com.civdevops.petcam.core.model.camera.CaptureMode
import com.civdevops.petcam.core.model.camera.FlashMode
import com.civdevops.petcam.core.model.camera.VideoQuality
import com.civdevops.petcam.core.model.settings.AppSettings
import com.civdevops.petcam.core.model.settings.AudioSettings
import com.civdevops.petcam.core.model.settings.CameraSettings
import com.civdevops.petcam.core.model.settings.ExperienceSettings
import com.civdevops.petcam.core.model.settings.PetSoundVolumeMode
import com.civdevops.petcam.core.model.settings.SharingSettings

/** Settings fixture matching the shipped defaults (handoff section 9.3). */
object TestSettings {
    val default = AppSettings(
        camera = CameraSettings(
            defaultMode = CaptureMode.PHOTO,
            defaultLens = CameraLens.BACK,
            flashMode = FlashMode.OFF,
            videoQuality = VideoQuality.FHD,
            recordAudio = true,
        ),
        audio = AudioSettings(
            defaultCategory = PetSoundCategories.Dogs,
            volumeMode = PetSoundVolumeMode.FollowDevice,
            customVolumePercent = 75,
            loopDuringRecording = false,
            playOnPhotoCapture = true,
            autoPlayOnSoundSelection = false,
        ),
        sharing = SharingSettings(
            autoOpenShareAfterCapture = false,
            preferredQuickShareTarget = null,
        ),
        experience = ExperienceSettings(
            keepScreenAwakeWhileRecording = true,
            hapticsEnabled = true,
            showOnlyAppMedia = true,
            confirmDelete = true,
        ),
    )
}
