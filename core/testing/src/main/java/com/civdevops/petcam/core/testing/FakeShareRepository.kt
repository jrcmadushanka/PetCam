package com.civdevops.petcam.core.testing

import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.domain.repository.ShareRepository
import com.civdevops.petcam.domain.share.ShareFailure
import com.civdevops.petcam.domain.share.ShareLaunchResult

/**
 * Records every launch. [availableByMime] decides which quick targets resolve per MIME type;
 * targets in [failingTargets] fail to launch (e.g. uninstalled between check and launch).
 */
class FakeShareRepository(
    var availableByMime: Map<String, Set<QuickShareTarget>> = emptyMap(),
    var failingTargets: Set<QuickShareTarget> = emptySet(),
    var sharesheetResult: ShareLaunchResult = ShareLaunchResult.Presented,
) : ShareRepository {
    val launches = mutableListOf<Pair<MediaItem, QuickShareTarget?>>()

    override suspend fun getAvailableQuickShareTargets(mimeType: String): Set<QuickShareTarget> =
        availableByMime[mimeType].orEmpty()

    override suspend fun launchShare(media: MediaItem, target: QuickShareTarget?): ShareLaunchResult {
        launches += media to target
        return when {
            target == null -> sharesheetResult
            target in failingTargets -> ShareLaunchResult.Failed(ShareFailure.NO_SHARE_TARGET)
            else -> ShareLaunchResult.Presented
        }
    }
}
