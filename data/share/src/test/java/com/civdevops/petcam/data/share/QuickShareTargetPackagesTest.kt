package com.civdevops.petcam.data.share

import com.civdevops.petcam.core.model.share.QuickShareTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickShareTargetPackagesTest {
    @Test
    fun nothingInstalledMeansNoQuickTargets() {
        assertEquals(emptySet<QuickShareTarget>(), QuickShareTargetPackages.available(setOf("com.android.messaging")))
    }

    @Test
    fun anyKnownPackageVariantEnablesItsTarget() {
        val receivers = setOf("com.ss.android.ugc.trill", "com.whatsapp.w4b", "com.android.messaging")
        assertEquals(
            setOf(QuickShareTarget.TIKTOK, QuickShareTarget.WHATSAPP),
            QuickShareTargetPackages.available(receivers),
        )
        assertEquals("com.ss.android.ugc.trill", QuickShareTargetPackages.packageFor(QuickShareTarget.TIKTOK, receivers))
    }

    @Test
    fun preferredPackageVariantWinsWhenBothInstalled() {
        val receivers = setOf("com.whatsapp", "com.whatsapp.w4b")
        assertEquals("com.whatsapp", QuickShareTargetPackages.packageFor(QuickShareTarget.WHATSAPP, receivers))
    }

    @Test
    fun uninstalledTargetHasNoPackage() {
        assertNull(QuickShareTargetPackages.packageFor(QuickShareTarget.CAPCUT, setOf("com.instagram.android")))
    }
}
