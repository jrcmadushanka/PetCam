package com.civdevops.petcam.core.model.settings

data class ExperienceSettings(
    val keepScreenAwakeWhileRecording: Boolean,
    val hapticsEnabled: Boolean,
    val confirmDelete: Boolean,
)