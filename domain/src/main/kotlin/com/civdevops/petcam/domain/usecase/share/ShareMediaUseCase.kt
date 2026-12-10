package com.civdevops.petcam.domain.usecase.share

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.domain.repository.MediaRepository
import com.civdevops.petcam.domain.repository.SettingsRepository
import com.civdevops.petcam.domain.repository.ShareRepository
import com.civdevops.petcam.domain.share.ShareFailure
import com.civdevops.petcam.domain.share.ShareLaunchResult
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Shares one saved item. The Sharesheet is the guaranteed path: a requested quick target is
 * used only if it can receive this MIME type, and if launching it fails the Sharesheet opens
 * instead.
 */
class ShareMediaUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val shareRepository: ShareRepository,
    private val resolveQuickShareTarget: ResolveQuickShareTargetUseCase,
) {
    suspend operator fun invoke(
        mediaId: MediaId,
        requestedTarget: QuickShareTarget?,
    ): ShareLaunchResult {
        val media = mediaRepository.getMedia(mediaId)
            ?: return ShareLaunchResult.Failed(ShareFailure.MEDIA_UNAVAILABLE)
        val target = resolveQuickShareTarget(requestedTarget, media.mimeType)
        if (target != null) {
            val direct = shareRepository.launchShare(media, target)
            if (direct is ShareLaunchResult.Presented) return direct
        }
        return shareRepository.launchShare(media, null)
    }
}

/**
 * "Auto-open share after save": only runs for media that finished saving, and only when the
 * setting is on. Returns null when sharing was not requested.
 */
class ShareAfterCaptureUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val shareMedia: ShareMediaUseCase,
) {
    suspend operator fun invoke(savedMediaId: MediaId): ShareLaunchResult? {
        val sharing = settingsRepository.observeSettings().first().sharing
        if (!sharing.autoOpenShareAfterCapture) return null
        return shareMedia(savedMediaId, sharing.preferredQuickShareTarget)
    }
}

/** Quick targets that can receive [mimeType], the user's preferred target first. */
class GetQuickShareTargetsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val shareRepository: ShareRepository,
) {
    suspend operator fun invoke(mimeType: String): List<QuickShareTarget> {
        val preferred = settingsRepository.observeSettings().first().sharing.preferredQuickShareTarget
        val available = shareRepository.getAvailableQuickShareTargets(mimeType)
        return QuickShareTarget.entries
            .filter { it in available }
            .sortedBy { if (it == preferred) 0 else 1 }
    }
}
