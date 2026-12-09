package com.civdevops.petcam.domain.media

/** Which media the gallery shows. */
enum class MediaFilter {
    /** Only media Pet Cam saved, identified by its `PetCam` folder convention. */
    APP_ONLY,

    /** Every photo and video the app is allowed to read. */
    ALL,
}
