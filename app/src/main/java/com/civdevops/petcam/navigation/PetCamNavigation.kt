package com.civdevops.petcam.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Typed, serializable destinations; the back stack survives process recreation. */
@Serializable
data object CameraKey : NavKey

@Serializable
data object GalleryKey : NavKey

@Serializable
data class MediaViewerKey(val mediaId: String) : NavKey

@Serializable
data object SettingsKey : NavKey

/**
 * Back-stack rules, kept apart from Compose so they are unit-testable. Camera is always the
 * root and is never popped.
 */
class PetCamNavigator(private val backStack: MutableList<NavKey>) {

    fun openSettings() = push(SettingsKey)

    fun openGallery() = push(GalleryKey)

    /**
     * Opens [mediaId]. Choosing another item while a viewer is showing (e.g. in the expanded
     * list-detail layout) replaces the detail instead of stacking viewers.
     */
    fun openMedia(mediaId: String) {
        val key = MediaViewerKey(mediaId)
        when (backStack.lastOrNull()) {
            key -> Unit
            is MediaViewerKey -> backStack[backStack.lastIndex] = key
            else -> backStack.add(key)
        }
    }

    /** System/toolbar back: pops one destination, never the camera root. */
    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    /** Gallery's "back to camera": leaves gallery and any open viewer in one step. */
    fun backToCamera() {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    private fun push(key: NavKey) {
        if (backStack.lastOrNull() != key) backStack.add(key)
    }
}
