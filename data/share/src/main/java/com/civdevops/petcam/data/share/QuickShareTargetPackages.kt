package com.civdevops.petcam.data.share

import com.civdevops.petcam.core.model.share.QuickShareTarget

/**
 * Known package names per convenience target, most common first. These are candidates only:
 * a target is offered only after the platform confirms the package is installed and accepts
 * the exact MIME type being shared.
 */
internal object QuickShareTargetPackages {
    val candidates: Map<QuickShareTarget, List<String>> = mapOf(
        QuickShareTarget.TIKTOK to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        QuickShareTarget.CAPCUT to listOf("com.lemon.lvoverseas"),
        QuickShareTarget.INSTAGRAM to listOf("com.instagram.android"),
        QuickShareTarget.WHATSAPP to listOf("com.whatsapp", "com.whatsapp.w4b"),
    )

    /** Targets whose candidate packages appear among [receivers] (packages that accept the send). */
    fun available(receivers: Set<String>): Set<QuickShareTarget> =
        candidates.filterValues { packages -> packages.any { it in receivers } }.keys

    /** First installed receiver package for [target], if any. */
    fun packageFor(target: QuickShareTarget, receivers: Set<String>): String? =
        candidates[target].orEmpty().firstOrNull { it in receivers }
}
