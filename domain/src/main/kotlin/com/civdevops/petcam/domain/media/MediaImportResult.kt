package com.civdevops.petcam.domain.media

/** Outcome of adding items picked from the user's photos. */
data class MediaImportResult(
    val added: Int,
    /** Already in the gallery, either added before or captured by Pet Cam. */
    val alreadyPresent: Int,
    /** Unreadable or no longer available. */
    val failed: Int,
    /** The import cap was hit, so some items were skipped (counted in [failed]). */
    val limitReached: Boolean = false,
)
