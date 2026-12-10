package com.civdevops.petcam.data.share

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.anyIntent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.espresso.intent.matcher.IntentMatchers.hasFlag
import androidx.test.espresso.intent.matcher.IntentMatchers.hasType
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.domain.share.ShareFailure
import com.civdevops.petcam.domain.share.ShareLaunchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidShareRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = AndroidShareRepository(context, Dispatchers.IO)
    private val photo = MediaItem.Photo(MediaId("content://media/external/images/media/1"), 1_000)
    private val video = MediaItem.Video(MediaId("content://media/external/video/media/2"), 2_000, 4_000)

    @Before
    fun stubOutgoingIntents() {
        Intents.init()
        // Never actually open another app during tests.
        intending(anyIntent()).respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))
    }

    @After
    fun release() = Intents.release()

    @Test
    fun photoOpensSharesheetWithImageTypeStreamAndReadGrant() = runBlocking {
        assertEquals(ShareLaunchResult.Presented, repository.launchShare(photo, null))

        intended(
            allOf(
                hasAction(Intent.ACTION_CHOOSER),
                hasFlag(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                hasExtra(
                    org.hamcrest.Matchers.equalTo(Intent.EXTRA_INTENT),
                    allOf(
                        hasAction(Intent.ACTION_SEND),
                        hasType("image/jpeg"),
                        hasFlag(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        hasExtra(Intent.EXTRA_STREAM, android.net.Uri.parse(photo.id.rawValue)),
                    ),
                ),
            ),
        )
    }

    @Test
    fun videoUsesVideoMimeType() = runBlocking {
        repository.launchShare(video, null)

        intended(
            allOf(
                hasAction(Intent.ACTION_CHOOSER),
                hasExtra(org.hamcrest.Matchers.equalTo(Intent.EXTRA_INTENT), hasType("video/mp4")),
            ),
        )
    }

    @Test
    fun absentQuickTargetIsNotOfferedAndCannotLaunch() = runBlocking {
        val available = repository.getAvailableQuickShareTargets("image/jpeg")
        // Emulators ship none of these apps; on a device with one installed, skip.
        assumeTrue(QuickShareTarget.CAPCUT !in available)

        assertEquals(
            ShareLaunchResult.Failed(ShareFailure.NO_SHARE_TARGET),
            repository.launchShare(photo, QuickShareTarget.CAPCUT),
        )
    }
}
