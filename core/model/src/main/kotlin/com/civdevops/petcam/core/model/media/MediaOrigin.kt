package com.civdevops.petcam.core.model.media

/** Where a gallery item came from. */
enum class MediaOrigin {
    /** Captured and owned by Pet Cam. */
    CAPTURED,

    /** Picked from the user's photos with the system photo picker; Pet Cam doesn't own it. */
    IMPORTED,
}
