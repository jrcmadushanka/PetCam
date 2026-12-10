package com.civdevops.petcam.domain.usecase.share

import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.core.testing.FakeShareRepository
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ResolveQuickShareTargetUseCaseTest {
    private val repository = FakeShareRepository(
        availableByMime = mapOf(
            "image/jpeg" to setOf(QuickShareTarget.TIKTOK, QuickShareTarget.INSTAGRAM),
            "video/mp4" to setOf(QuickShareTarget.CAPCUT),
        ),
    )
    private val useCase = ResolveQuickShareTargetUseCase(repository)

    @Test
    fun `preferred target is returned when available`() = runBlocking {
        assertEquals(QuickShareTarget.TIKTOK, useCase(QuickShareTarget.TIKTOK, "image/jpeg"))
    }

    @Test
    fun `null is returned when preferred target is unavailable`() = runBlocking {
        assertNull(useCase(QuickShareTarget.WHATSAPP, "image/jpeg"))
    }

    @Test
    fun `availability is checked per MIME type`() = runBlocking {
        assertNull(useCase(QuickShareTarget.TIKTOK, "video/mp4"))
        assertEquals(QuickShareTarget.CAPCUT, useCase(QuickShareTarget.CAPCUT, "video/mp4"))
    }

    @Test
    fun `null is returned when there is no preferred target`() = runBlocking {
        assertNull(useCase(null, "image/jpeg"))
    }
}
