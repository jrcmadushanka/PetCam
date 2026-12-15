package com.civdevops.petcam.core.model.settings

data class ExperienceSettings(
    val keepScreenAwakeWhileRecording: Boolean,
    val hapticsEnabled: Boolean,
    val confirmDelete: Boolean,
    /** Landscape camera controls on the left edge of the screen instead of the right. */
    val leftHandedControls: Boolean = false,
)