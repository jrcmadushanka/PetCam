package com.civdevops.petcam.feature.camera

enum class CameraPreviewStatus {
    PERMISSION_REQUIRED,

    /** Denied and Android will no longer show the dialog: only system settings can grant it. */
    PERMISSION_BLOCKED,
    STARTING,
    READY,
    FAILED,
}