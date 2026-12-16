package com.civdevops.petcam.data.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.media.MediaOrigin
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaImportResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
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
    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val importedStore = ImportedMediaStore(
        PreferenceDataStoreFactory.create(scope = storeScope) {
            context.preferencesDataStoreFile("imported_test_${System.nanoTime()}")
        },
    )
    private val repository = MediaStoreMediaRepository(context, Dispatchers.IO, importedStore)
    private val cleanup = mutableListOf<Uri>()

    @Before
    fun scopedStorageOnly() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
    }

    @After
    fun tearDown() {
        cleanup.forEach { context.contentResolver.delete(it, null, null) }
        storeScope.cancel()
    }

    @Test
    fun savedPhotoAppearsInAppMediaAndDisappearsAfterDelete() = runBlocking {
        val id = photos.savePhoto("PETCAM_REPO_${System.currentTimeMillis()}.jpg") { it.write(TINY_JPEG) }
        try {
            val listed = withTimeout(TIMEOUT) {
                repository.observeMedia().first { items -> items.any { it.id == id } }
            }
            val item = listed.first { it.id == id }
            assertTrue(item is MediaItem.Photo)
            assertEquals("image/jpeg", item.mimeType)
            assertEquals(item, repository.getMedia(id))

            assertEquals(MediaDeleteResult.Deleted, repository.deleteMedia(id))

            withTimeout(TIMEOUT) {
                repository.observeMedia().first { items -> items.none { it.id == id } }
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
            repository.observeMedia().collect { emissions.send(it) }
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

    @Test
    fun importedItemJoinsTheGalleryAndRemovingItKeepsTheOriginal() = runBlocking {
        val outside = insertPhotoOutsidePetCam("PETCAM_IMPORT_${System.currentTimeMillis()}.jpg")
        val id = MediaId(outside.toString())

        assertEquals(MediaImportResult(added = 1, alreadyPresent = 0, failed = 0), repository.importMedia(listOf(id)))
        val listed = withTimeout(TIMEOUT) {
            repository.observeMedia().first { items -> items.any { it.id == id } }
        }
        val item = listed.first { it.id == id }
        assertTrue(item is MediaItem.Photo)
        assertEquals(MediaOrigin.IMPORTED, item.origin)
        assertEquals(item, repository.getMedia(id))

        // Picking it again doesn't add a second copy.
        assertEquals(MediaImportResult(added = 0, alreadyPresent = 1, failed = 0), repository.importMedia(listOf(id)))

        assertEquals(MediaDeleteResult.Deleted, repository.deleteMedia(id))
        withTimeout(TIMEOUT) {
            repository.observeMedia().first { items -> items.none { it.id == id } }
        }
        val stillThere = context.contentResolver.query(outside, null, null, null, null)?.use { it.count }
        assertEquals(1, stillThere)
    }

    @Test
    fun pickingOneOfPetCamsOwnCapturesDoesNotDuplicateIt() = runBlocking {
        val id = photos.savePhoto("PETCAM_OWN_${System.currentTimeMillis()}.jpg") { it.write(TINY_JPEG) }
        cleanup += id.rawValue.let(Uri::parse)

        assertEquals(MediaImportResult(added = 0, alreadyPresent = 1, failed = 0), repository.importMedia(listOf(id)))
        val listed = withTimeout(TIMEOUT) {
            repository.observeMedia().first { items -> items.any { it.id == id } }
        }
        assertEquals(1, listed.count { it.id == id })
        assertEquals(MediaOrigin.CAPTURED, listed.first { it.id == id }.origin)
    }

    @Test
    fun unreadableItemsAreReportedAsFailed() = runBlocking {
        val missing = MediaId("content://media/external/images/media/999999999")

        assertEquals(MediaImportResult(added = 0, alreadyPresent = 0, failed = 1), repository.importMedia(listOf(missing)))
        assertTrue(importedStore.current().isEmpty())
    }

    private fun insertPhotoOutsidePetCam(name: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PetCamImportTest")
        }
        val uri = requireNotNull(context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
        requireNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(TINY_JPEG) }
        cleanup += uri
        return uri
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val TINY_JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
    }
}
