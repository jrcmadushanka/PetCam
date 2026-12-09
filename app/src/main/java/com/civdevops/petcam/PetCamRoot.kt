package com.civdevops.petcam

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.civdevops.petcam.camera.CameraPreviewHost
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.data.camera.CameraXSession
import com.civdevops.petcam.feature.gallery.GalleryRoute
import com.civdevops.petcam.feature.gallery.LatestMediaButton
import com.civdevops.petcam.feature.mediaviewer.MediaViewerRoute
import com.civdevops.petcam.feature.settings.SettingsRoute
import com.civdevops.petcam.navigation.CameraKey
import com.civdevops.petcam.navigation.GalleryKey
import com.civdevops.petcam.navigation.MediaViewerKey
import com.civdevops.petcam.navigation.PetCamNavigator
import com.civdevops.petcam.navigation.SettingsKey

/**
 * The single navigation host. Camera and Settings are single-pane; Gallery and Viewer form an
 * adaptive list-detail pair (side by side on expanded widths, separate screens on compact).
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun PetCamRoot(cameraXSession: CameraXSession) {
    val backStack = rememberNavBackStack(CameraKey)
    val navigator = remember(backStack) { PetCamNavigator(backStack) }
    // No partition spacer between panes: it renders as a bright seam against the dark camera
    // theme (see the Navigation 3 Material list-detail recipe, b/418201867).
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val directive = remember(windowAdaptiveInfo) {
        calculatePaneScaffoldDirective(windowAdaptiveInfo).copy(horizontalPartitionSpacerSize = 0.dp)
    }
    val listDetail = rememberListDetailSceneStrategy<NavKey>(directive = directive)

    NavDisplay(
        backStack = backStack,
        onBack = navigator::back,
        sceneStrategies = listOf(listDetail),
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            // Scopes each ViewModel to its entry, so every viewer key gets its own instance.
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<CameraKey> {
                CameraPreviewHost(
                    cameraXSession = cameraXSession,
                    onOpenSettings = navigator::openSettings,
                    latestMediaContent = { LatestMediaButton(onOpenGallery = navigator::openGallery) },
                )
            }
            entry<GalleryKey>(
                metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { ViewerPlaceholder() }),
            ) {
                GalleryRoute(
                    onBack = navigator::backToCamera,
                    onOpenMedia = { navigator.openMedia(it.rawValue) },
                )
            }
            entry<MediaViewerKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                // In the two-pane scene, NavDisplay's own back would exit the whole scene
                // (gallery + viewer). Closing only the viewer keeps Back the same at all widths.
                BackHandler(onBack = navigator::back)
                MediaViewerRoute(
                    mediaId = MediaId(key.mediaId),
                    onBack = navigator::back,
                    onShare = null, // Sharesheet arrives in Phase 11.
                )
            }
            entry<SettingsKey> { SettingsRoute() }
        },
    )
}

@Composable
private fun ViewerPlaceholder() {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.viewer_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}
