package com.civdevops.petcam.feature.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.media.MediaOrigin
import com.civdevops.petcam.core.ui.formatMediaDuration
import java.text.DateFormat
import java.util.Date

const val GALLERY_GRID_TAG = "gallery_grid"
const val GALLERY_EMPTY_TAG = "gallery_empty"
const val GALLERY_ERROR_TAG = "gallery_error"
const val GALLERY_LOADING_TAG = "gallery_loading"
const val GALLERY_IMPORTING_TAG = "gallery_importing"

/**
 * Stateless gallery: renders [uiState] and forwards events. [onAddFromPhotos] opens the system
 * photo picker, whose result comes back as [GalleryAction.Import].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    uiState: GalleryUiState,
    onBack: () -> Unit,
    onOpenMedia: (MediaId) -> Unit,
    onAction: (GalleryAction) -> Unit,
    modifier: Modifier = Modifier,
    importState: GalleryImportState = GalleryImportState(),
    onAddFromPhotos: () -> Unit = {},
) {
    val snackbar = remember { SnackbarHostState() }
    val notice = importState.notice?.let { noticeMessage(it) }
    LaunchedEffect(notice) {
        if (notice != null) {
            snackbar.showSnackbar(notice)
            onAction(GalleryAction.NoticeShown)
        }
    }
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.gallery_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.gallery_back))
                    }
                },
                actions = {
                    if (importState.importing) {
                        val adding = stringResource(R.string.gallery_importing)
                        CircularProgressIndicator(
                            Modifier
                                .padding(12.dp)
                                .size(24.dp)
                                .testTag(GALLERY_IMPORTING_TAG)
                                .semantics { contentDescription = adding },
                            strokeWidth = 3.dp,
                        )
                    } else {
                        IconButton(onClick = onAddFromPhotos) {
                            Icon(Icons.Rounded.AddPhotoAlternate, stringResource(R.string.gallery_add_from_photos))
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (uiState) {
            GalleryUiState.Loading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                val loading = stringResource(R.string.gallery_loading)
                CircularProgressIndicator(
                    Modifier.testTag(GALLERY_LOADING_TAG).semantics { contentDescription = loading },
                )
            }

            GalleryUiState.Empty -> GalleryMessage(
                icon = Icons.Rounded.PhotoLibrary,
                title = stringResource(R.string.gallery_empty_title),
                body = stringResource(R.string.gallery_empty_body),
                modifier = Modifier.padding(padding).testTag(GALLERY_EMPTY_TAG),
                action = {
                    Button(onClick = onAddFromPhotos, enabled = !importState.importing) {
                        Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.gallery_add_from_photos))
                    }
                },
            )

            GalleryUiState.Error -> GalleryMessage(
                icon = Icons.Rounded.BrokenImage,
                title = stringResource(R.string.gallery_error_title),
                body = stringResource(R.string.gallery_error_body),
                modifier = Modifier.padding(padding).testTag(GALLERY_ERROR_TAG),
                action = {
                    Button(onClick = { onAction(GalleryAction.Retry) }) {
                        Text(stringResource(R.string.gallery_retry))
                    }
                },
            )

            is GalleryUiState.Content -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier.fillMaxSize().testTag(GALLERY_GRID_TAG),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 2.dp,
                    bottom = padding.calculateBottomPadding() + 2.dp,
                    start = 2.dp,
                    end = 2.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(uiState.items, key = { it.id.rawValue }, contentType = { it.type }) { item ->
                    MediaTile(item, onClick = { onOpenMedia(item.id) })
                }
            }
        }
    }
}

@Composable
private fun MediaTile(item: MediaItem, onClick: () -> Unit) {
    val description = mediaDescription(item)
    val openLabel = stringResource(R.string.gallery_open)
    Box(
        Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClickLabel = openLabel, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        // Coil sizes the request to the tile, so the grid never decodes full-resolution media.
        AsyncImage(
            model = item.id.rawValue,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (item is MediaItem.Video) {
            val badge = cameraControlColors()
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .background(badge.container, RoundedCornerShape(4.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = badge.content, modifier = Modifier.size(14.dp))
                Text(
                    formatMediaDuration(item.durationMillis),
                    color = badge.content,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun GalleryMessage(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        action?.invoke()
    }
}

@Composable
internal fun mediaDescription(item: MediaItem): String {
    val date = remember(item.createdAtEpochMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.createdAtEpochMillis))
    }
    val imported = item.origin == MediaOrigin.IMPORTED
    return when (item) {
        is MediaItem.Photo -> stringResource(
            if (imported) R.string.gallery_imported_photo_description else R.string.gallery_photo_description,
            date,
        )
        is MediaItem.Video -> stringResource(
            if (imported) R.string.gallery_imported_video_description else R.string.gallery_video_description,
            formatMediaDuration(item.durationMillis),
            date,
        )
    }
}

@Composable
private fun noticeMessage(notice: GalleryNotice): String = when (notice) {
    is GalleryNotice.Added -> if (notice.failed == 0) {
        pluralStringResource(R.plurals.gallery_import_added, notice.count, notice.count)
    } else {
        stringResource(R.string.gallery_import_partly, notice.count, notice.failed)
    }
    GalleryNotice.AlreadyAdded -> stringResource(R.string.gallery_import_already)
    GalleryNotice.AddFailed -> stringResource(R.string.gallery_import_failed)
    GalleryNotice.LimitReached -> stringResource(R.string.gallery_import_limit)
    GalleryNotice.PickerUnavailable -> stringResource(R.string.gallery_import_no_picker)
}
