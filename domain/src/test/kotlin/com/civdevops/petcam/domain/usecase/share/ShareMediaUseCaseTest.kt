package com.civdevops.petcam.domain.usecase.share

import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.core.testing.FakeMediaRepository
import com.civdevops.petcam.core.testing.FakeSettingsRepository
import com.civdevops.petcam.core.testing.FakeShareRepository
import com.civdevops.petcam.core.testing.TestSettings
import com.civdevops.petcam.domain.share.ShareFailure
import com.civdevops.petcam.domain.share.ShareLaunchResult
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShareMediaUseCaseTest {
    private val photo = MediaItem.Photo(MediaId("content://media/1"), 1_000)
    private val video = MediaItem.Video(MediaId("content://media/2"), 2_000, 3_000)
    private val media = FakeMediaRepository(appMedia = listOf(photo, video))
    private val share = FakeShareRepository(
        availableByMime = mapOf(
            "image/jpeg" to setOf(QuickShareTarget.INSTAGRAM, QuickShareTarget.WHATSAPP),
            "video/mp4" to setOf(QuickShareTarget.TIKTOK),
        ),
    )
    private val shareMedia = ShareMediaUseCase(media, share, ResolveQuickShareTargetUseCase(share))

    @Test
    fun `no target opens the Sharesheet`() = runBlocking {
        assertEquals(ShareLaunchResult.Presented, shareMedia(photo.id, null))
        assertEquals(listOf<Pair<MediaItem, QuickShareTarget?>>(photo to null), share.launches)
    }

    @Test
    fun `available target launches directly`() = runBlocking {
        shareMedia(photo.id, QuickShareTarget.INSTAGRAM)
        assertEquals(listOf<Pair<MediaItem, QuickShareTarget?>>(photo to QuickShareTarget.INSTAGRAM), share.launches)
    }

    @Test
    fun `missing target falls back to the Sharesheet without trying it`() = runBlocking {
        shareMedia(video.id, QuickShareTarget.CAPCUT)
        assertEquals(listOf<Pair<MediaItem, QuickShareTarget?>>(video to null), share.launches)
    }

    @Test
    fun `failed target launch falls back to the Sharesheet`() = runBlocking {
        share.failingTargets = setOf(QuickShareTarget.TIKTOK)

        val result = shareMedia(video.id, QuickShareTarget.TIKTOK)

        assertEquals(ShareLaunchResult.Presented, result)
        assertEquals(
            listOf<Pair<MediaItem, QuickShareTarget?>>(video to QuickShareTarget.TIKTOK, video to null),
            share.launches,
        )
    }

    @Test
    fun `missing media is reported without launching`() = runBlocking {
        val result = shareMedia(MediaId("content://media/404"), null)
        assertEquals(ShareLaunchResult.Failed(ShareFailure.MEDIA_UNAVAILABLE), result)
        assertEquals(emptyList(), share.launches)
    }

    @Test
    fun `auto share does nothing when the setting is off`() = runBlocking {
        val autoShare = ShareAfterCaptureUseCase(FakeSettingsRepository(), shareMedia)
        assertNull(autoShare(photo.id))
        assertEquals(emptyList(), share.launches)
    }

    @Test
    fun `auto share uses the preferred target when on`() = runBlocking {
        val settings = TestSettings.default.copy(
            sharing = TestSettings.default.sharing.copy(
                autoOpenShareAfterCapture = true,
                preferredQuickShareTarget = QuickShareTarget.WHATSAPP,
            ),
        )
        val autoShare = ShareAfterCaptureUseCase(FakeSettingsRepository(settings), shareMedia)

        assertEquals(ShareLaunchResult.Presented, autoShare(photo.id))
        assertEquals(listOf<Pair<MediaItem, QuickShareTarget?>>(photo to QuickShareTarget.WHATSAPP), share.launches)
    }

    @Test
    fun `quick targets are filtered by MIME type with preferred first`() = runBlocking {
        val settings = TestSettings.default.copy(
            sharing = TestSettings.default.sharing.copy(preferredQuickShareTarget = QuickShareTarget.WHATSAPP),
        )
        val targets = GetQuickShareTargetsUseCase(FakeSettingsRepository(settings), share)

        assertEquals(listOf(QuickShareTarget.WHATSAPP, QuickShareTarget.INSTAGRAM), targets("image/jpeg"))
        assertEquals(listOf(QuickShareTarget.TIKTOK), targets("video/mp4"))
        assertEquals(emptyList(), targets("image/png"))
    }
}
