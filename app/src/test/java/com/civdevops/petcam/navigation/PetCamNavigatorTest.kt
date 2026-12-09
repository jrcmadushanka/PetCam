package com.civdevops.petcam.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PetCamNavigatorTest {
    private val stack = mutableListOf<NavKey>(CameraKey)
    private val navigator = PetCamNavigator(stack)

    @Test
    fun cameraToGalleryToViewerAndBack() {
        navigator.openGallery()
        navigator.openMedia("content://media/1")
        assertEquals(listOf(CameraKey, GalleryKey, MediaViewerKey("content://media/1")), stack)

        navigator.back()
        assertEquals(listOf<NavKey>(CameraKey, GalleryKey), stack)
        navigator.back()
        assertEquals(listOf<NavKey>(CameraKey), stack)
    }

    @Test
    fun cameraRootIsNeverPopped() {
        navigator.back()
        navigator.backToCamera()
        assertEquals(listOf<NavKey>(CameraKey), stack)
    }

    @Test
    fun choosingAnotherItemReplacesTheViewer() {
        navigator.openGallery()
        navigator.openMedia("content://media/1")
        navigator.openMedia("content://media/2")
        navigator.openMedia("content://media/2")

        assertEquals(listOf(CameraKey, GalleryKey, MediaViewerKey("content://media/2")), stack)
    }

    @Test
    fun galleryBackLeavesGalleryAndViewerTogether() {
        navigator.openGallery()
        navigator.openMedia("content://media/1")
        navigator.backToCamera()

        assertEquals(listOf<NavKey>(CameraKey), stack)
    }

    @Test
    fun repeatedOpensDoNotStackDuplicates() {
        navigator.openSettings()
        navigator.openSettings()
        assertEquals(listOf(CameraKey, SettingsKey), stack)
    }

    @Test
    fun keysSurviveSerializationForProcessRecreation() {
        val viewer = MediaViewerKey("content://media/external/video/media/42")
        assertEquals(viewer, Json.decodeFromString<MediaViewerKey>(Json.encodeToString(viewer)))
        assertEquals(CameraKey, Json.decodeFromString<CameraKey>(Json.encodeToString(CameraKey)))
        assertEquals(GalleryKey, Json.decodeFromString<GalleryKey>(Json.encodeToString(GalleryKey)))
        assertEquals(SettingsKey, Json.decodeFromString<SettingsKey>(Json.encodeToString(SettingsKey)))
    }
}
