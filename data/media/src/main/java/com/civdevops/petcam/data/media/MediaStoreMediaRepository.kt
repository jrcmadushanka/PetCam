package com.civdevops.petcam.data.media

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.net.toUri
import com.civdevops.petcam.core.common.IoDispatcher
import com.civdevops.petcam.core.model.MediaId
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaFilter
import com.civdevops.petcam.domain.repository.MediaRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MediaStore is the source of truth for captured media (no Room mirror). App ownership uses the
 * `PetCam` folder convention the storage classes write to: `Pictures/PetCam` and `Movies/PetCam`.
 *
 * On Android 10+ the app holds no broad media-read permission, so MediaStore only returns items
 * this app created; [MediaFilter.ALL] therefore widens the result only where the platform grants
 * access (Android 9 and below with the storage permission).
 */
@Singleton
class MediaStoreMediaRepository @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : MediaRepository {

    private val resolver: ContentResolver = context.contentResolver

    override fun observeMedia(filter: MediaFilter): Flow<List<MediaItem>> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(IMAGES, true, observer)
        resolver.registerContentObserver(VIDEOS, true, observer)
        trySend(Unit)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }
        // Bursts of change notifications (e.g. a pending row being published) collapse into
        // one re-query of the latest state.
        .conflate()
        .map { queryAll(filter) }
        .flowOn(ioDispatcher)

    override suspend fun getMedia(id: MediaId): MediaItem? = withContext(ioDispatcher) {
        val uri = id.rawValue.toUri()
        val isVideo = uri.isVideoUri()
        try {
            resolver.query(uri, projection(isVideo), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.toMediaItem(isVideo, uri) else null
            }
        } catch (error: SecurityException) {
            Log.w(TAG, "Media lookup not permitted", error)
            null
        }
    }

    override suspend fun deleteMedia(id: MediaId): MediaDeleteResult = withContext(ioDispatcher) {
        try {
            if (resolver.delete(id.rawValue.toUri(), null, null) > 0) {
                MediaDeleteResult.Deleted
            } else {
                MediaDeleteResult.NotFound
            }
        } catch (error: SecurityException) {
            // Scoped storage reports a row that no longer exists as an access failure, because
            // ownership can't be proven for it. Only a still-present item is truly not permitted.
            if (getMedia(id) == null) return@withContext MediaDeleteResult.NotFound
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && error is RecoverableSecurityException) {
                Log.w(TAG, "Delete needs user consent for another app's media", error)
            } else {
                Log.w(TAG, "Delete not permitted", error)
            }
            MediaDeleteResult.NotPermitted
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Delete failed for malformed media reference", error)
            MediaDeleteResult.NotFound
        }
    }

    private fun queryAll(filter: MediaFilter): List<MediaItem> =
        query(isVideo = false, filter) + query(isVideo = true, filter)

    private fun query(isVideo: Boolean, filter: MediaFilter): List<MediaItem> {
        val collection = if (isVideo) VIDEOS else IMAGES
        val (selection, args) = selection(isVideo, filter)
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        return try {
            resolver.query(collection, projection(isVideo), selection, args, sortOrder)?.use { cursor ->
                buildList(cursor.count) {
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                        add(cursor.toMediaItem(isVideo, ContentUris.withAppendedId(collection, id)))
                    }
                }
            }.orEmpty()
        } catch (error: SecurityException) {
            // Without read access the platform hides the collection; surface what we can.
            Log.w(TAG, "Media query not permitted", error)
            emptyList()
        }
    }

    private fun selection(isVideo: Boolean, filter: MediaFilter): Pair<String?, Array<String>?> {
        if (filter == MediaFilter.ALL) return null to null
        val folder = if (isVideo) APP_VIDEO_FOLDER else APP_PHOTO_FOLDER
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?" to arrayOf("$folder%")
        } else {
            @Suppress("DEPRECATION")
            "${MediaStore.MediaColumns.DATA} LIKE ?" to arrayOf("%/$folder%")
        }
    }

    private fun projection(isVideo: Boolean): Array<String> = buildList {
        add(MediaStore.MediaColumns._ID)
        add(MediaStore.MediaColumns.DATE_ADDED)
        add(MediaStore.MediaColumns.MIME_TYPE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.MediaColumns.DATE_TAKEN)
        if (isVideo) add(MediaStore.Video.VideoColumns.DURATION)
    }.toTypedArray()

    private fun Cursor.toMediaItem(isVideo: Boolean, uri: Uri): MediaItem {
        val createdAt = createdAtMillis().coerceAtLeast(0L)
        val mime = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE))
        return if (isVideo) {
            MediaItem.Video(
                id = MediaId(uri.toString()),
                createdAtEpochMillis = createdAt,
                durationMillis = getLong(getColumnIndexOrThrow(MediaStore.Video.VideoColumns.DURATION))
                    .coerceAtLeast(0L),
                mimeType = mime ?: DEFAULT_VIDEO_MIME,
            )
        } else {
            MediaItem.Photo(
                id = MediaId(uri.toString()),
                createdAtEpochMillis = createdAt,
                mimeType = mime ?: DEFAULT_PHOTO_MIME,
            )
        }
    }

    private fun Cursor.createdAtMillis(): Long {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val taken = getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            if (taken >= 0 && !isNull(taken) && getLong(taken) > 0) return getLong(taken)
        }
        return getLong(getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)) * 1_000L
    }

    private fun Uri.isVideoUri(): Boolean =
        toString().startsWith(VIDEOS.toString()) || pathSegments.contains("video")

    private companion object {
        const val TAG = "MediaStoreMediaRepo"
        const val APP_PHOTO_FOLDER = "Pictures/PetCam/"
        const val APP_VIDEO_FOLDER = "Movies/PetCam/"
        const val DEFAULT_PHOTO_MIME = "image/jpeg"
        const val DEFAULT_VIDEO_MIME = "video/mp4"
        val IMAGES: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val VIDEOS: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }
}
