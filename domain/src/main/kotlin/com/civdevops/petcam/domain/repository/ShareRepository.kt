package com.civdevops.petcam.domain.repository

import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.domain.share.ShareLaunchResult

interface ShareRepository {
    /** Quick-share targets that are installed and can receive [mimeType] right now. */
    suspend fun getAvailableQuickShareTargets(
        mimeType: String,
    ): Set<QuickShareTarget>

    /**
     * Opens [target] directly, or the Android Sharesheet when [target] is null. The receiving
     * app owns the import/post flow; nothing is posted silently.
     */
    suspend fun launchShare(
        media: MediaItem,
        target: QuickShareTarget?,
    ): ShareLaunchResult
}
