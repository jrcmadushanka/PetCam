package com.civdevops.petcam.data.media

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaStoreMediaRepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val photos = MediaStorePhotoStorage(context)
    private val repository = MediaStoreMediaRepository(context, Dispatchers.IO)

    @Before
    fun scopedStorageOnly() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
    }

    @Test
    fun savedPhotoAppearsInAppMediaAndDisappearsAfterDelete() = runBlocking {
        val id = photos.savePhoto("PETCAM_REPO_${System.currentTimeMillis()}.jpg") { it.write(TINY_JPEG) }
        try {
            val listed = withTimeout(TIMEOUT) {
                repository.observeMedia(MediaFilter.APP_ONLY).first { items -> items.any { it.id == id } }
            }
            val item = listed.first { it.id == id }
            assertTrue(item is MediaItem.Photo)
            assertEquals("image/jpeg", item.mimeType)
            assertEquals(item, repository.getMedia(id))

            assertEquals(MediaDeleteResult.Deleted, repository.deleteMedia(id))

            withTimeout(TIMEOUT) {
                repository.observeMedia(MediaFilter.APP_ONLY).first { items -> items.none { it.id == id } }
            }
            assertNull(repository.getMedia(id))
            assertEquals(MediaDeleteResult.NotFound, repository.deleteMedia(id))
        } finally {
            repository.deleteMedia(id)
        }
    }

    @Test
    fun liveObservationReEmitsWhenNewMediaIsSaved() = runBlocking {
        val emissions = Channel<List<MediaItem>>(Channel.UNLIMITED)
        val collector = launch(Dispatchers.IO) {
            repository.observeMedia(MediaFilter.APP_ONLY).collect { emissions.send(it) }
        }
        val before = withTimeout(TIMEOUT) { emissions.receive() }
        val id = photos.savePhoto("PETCAM_OBSERVE_${System.currentTimeMillis()}.jpg") { it.write(TINY_JPEG) }
        try {
            val after = withTimeout(TIMEOUT) {
                var latest = emissions.receive()
                while (latest.none { it.id == id }) latest = emissions.receive()
                latest
            }
            assertEquals(before.size + 1, after.size)
        } finally {
            collector.cancel()
            repository.deleteMedia(id)
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val TINY_JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
    }
}
