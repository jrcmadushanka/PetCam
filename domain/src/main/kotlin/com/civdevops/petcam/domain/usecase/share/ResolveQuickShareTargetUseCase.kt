package com.civdevops.petcam.domain.usecase.share

import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.domain.repository.ShareRepository
import javax.inject.Inject

/** The preferred target if it can actually receive [mimeType]; otherwise null (Sharesheet). */
class ResolveQuickShareTargetUseCase @Inject constructor(
    private val shareRepository: ShareRepository,
) {
    suspend operator fun invoke(
        preferredTarget: QuickShareTarget?,
        mimeType: String,
    ): QuickShareTarget? {
        if (preferredTarget == null) {
            return null
        }
        val availableTargets = shareRepository.getAvailableQuickShareTargets(mimeType)
        return preferredTarget.takeIf { target -> target in availableTargets }
    }
}
