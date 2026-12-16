package com.civdevops.petcam.data.media

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalMediaIdTest {
    private fun id(uri: String) = localMediaId(Uri.parse(uri))

    @Test
    fun localPickerAndMediaStoreUrisShareTheMediaStoreId() {
        assertEquals("36", id("content://media/picker/0/com.android.providers.media.photopicker/media/36"))
        assertEquals("36", id("content://media/picker_get_content/0/com.android.providers.media.photopicker/media/36"))
        assertEquals("36", id("content://media/external/images/media/36"))
        assertEquals("36", id("content://media/external_primary/video/media/36"))
    }

    @Test
    fun documentsProviderIdIsUnwrapped() {
        assertEquals("36", id("content://com.android.providers.media.documents/document/image%3A36"))
    }

    @Test
    fun cloudAndForeignUrisHaveNoLocalId() {
        assertNull(id("content://media/picker/0/com.google.android.apps.photos.cloudpicker/media/abc"))
        assertNull(id("content://media/picker/0/com.google.android.apps.photos.cloudpicker/media/123"))
        assertNull(id("content://com.example.files/photo/36"))
    }
}
