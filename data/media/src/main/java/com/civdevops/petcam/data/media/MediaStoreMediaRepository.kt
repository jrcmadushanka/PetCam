package com.civdevops.petcam.data.media

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.database.Cursor
import android.media.MediaMetadataRetriever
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
import com.civdevops.petcam.core.model.media.MediaOrigin
import com.civdevops.petcam.domain.media.MediaDeleteResult
import com.civdevops.petcam.domain.media.MediaImportResult
import com.civdevops.petcam.domain.repository.MediaRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MediaStore is the source of truth for captured media (no Room mirror). Pet Cam's media is
 * identified by the folder convention the storage classes write to: `Pictures/PetCam` and
 * `Movies/PetCam`. The app holds no broad media-read permission, so the platform only returns
 * items Pet Cam owns.
 *
 * Anything else, such as captures from before a reinstall, comes in through the system photo
 * picker: the picked URIs are kept in [ImportedMediaStore] with a persisted read grant, and
 * merged into the gallery here. Removing one drops the reference, never the original.
 */
@Singleton
class MediaStoreMediaRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val importedMedia: ImportedMediaStore,
) : MediaRepository {

    private val resolver: ContentResolver = context.contentResolver

    override fun observeMedia(): Flow<List<MediaItem>> =
        combine(mediaStoreChanges(), importedMedia.uris) { _, uris -> uris }
            // Bursts of change notifications (e.g. a pending row being published) collapse
            // into one re-query of the latest state.
            .conflate()
            .map { uris -> gallery(uris) }
            .flowOn(ioDispatcher)

    override suspend fun getMedia(id: MediaId): MediaItem? = withContext(ioDispatcher) {
        if (id.rawValue in importedMedia.current()) return@withContext readImported(id.rawValue)?.item
        val uri = id.rawValue.toUri()
        val isVideo = uri.isVideoUri()
        try {
            resolver.query(uri, projection(isVideo), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.toCapturedRow(isVideo, uri).item else null
            }
        } catch (error: SecurityException) {
            Log.w(TAG, "Media lookup not permitted", error)
            null
        }
    }

    override suspend fun importMedia(ids: List<MediaId>): MediaImportResult = withContext(ioDispatcher) {
        val alreadyImported = importedMedia.current()
        val knownKeys = queryCaptured().flatMapTo(HashSet()) { it.keys }
        alreadyImported.forEach { uri -> readImported(uri)?.keys?.let(knownKeys::addAll) }
        val capacity = (maxImported() - alreadyImported.size).coerceAtLeast(0)

        val accepted = mutableListOf<String>()
        var alreadyPresent = 0
        var failed = 0
        var limitReached = false
        for (uri in ids.map { it.rawValue }.distinct()) {
            if (uri in alreadyImported) {
                alreadyPresent++
                continue
            }
            val row = readImported(uri)
            when {
                row == null -> failed++
                row.keys.any { it in knownKeys } -> alreadyPresent++
                accepted.size >= capacity -> {
                    failed++
                    limitReached = true
                }
                else -> {
                    persistReadAccess(uri.toUri())
                    accepted += uri
                    knownKeys += row.keys
                }
            }
        }
        importedMedia.add(accepted)
        MediaImportResult(
            added = accepted.size,
            alreadyPresent = alreadyPresent,
            failed = failed,
            limitReached = limitReached,
        )
    }

    override suspend fun deleteMedia(id: MediaId): MediaDeleteResult = withContext(ioDispatcher) {
        if (id.rawValue in importedMedia.current()) {
            // Not Pet Cam's media: forget it and give the grant back, the original stays.
            releaseReadAccess(id.rawValue.toUri())
            importedMedia.remove(id.rawValue)
            return@withContext MediaDeleteResult.Deleted
        }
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

    private fun mediaStoreChanges(): Flow<Unit> = callbackFlow {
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

    private fun gallery(importedUris: Set<String>): List<MediaItem> {
        val captured = queryCaptured()
        val seen = captured.flatMapTo(HashSet()) { it.keys }
        // An added item that's also one of Pet Cam's own (same file) is shown once.
        val imported = importedUris.mapNotNull(::readImported).filter { row ->
            val duplicate = row.keys.any { it in seen }
            seen += row.keys
            !duplicate
        }
        return captured.map { it.item } + imported.map { it.item }
    }

    private fun queryCaptured(): List<Row> = query(isVideo = false) + query(isVideo = true)

    private fun query(isVideo: Boolean): List<Row> {
        val collection = if (isVideo) VIDEOS else IMAGES
        val (selection, args) = selection(isVideo)
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        return try {
            resolver.query(collection, projection(isVideo), selection, args, sortOrder)?.use { cursor ->
                buildList(cursor.count) {
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                        add(cursor.toCapturedRow(isVideo, ContentUris.withAppendedId(collection, id)))
                    }
                }
            }.orEmpty()
        } catch (error: SecurityException) {
            // Without read access the platform hides the collection; surface what we can.
            Log.w(TAG, "Media query not permitted", error)
            emptyList()
        }
    }

    private fun selection(isVideo: Boolean): Pair<String, Array<String>> {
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
        add(MediaStore.MediaColumns.DISPLAY_NAME)
        add(MediaStore.MediaColumns.SIZE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(MediaStore.MediaColumns.DATE_TAKEN)
        if (isVideo) add(MediaStore.Video.VideoColumns.DURATION)
    }.toTypedArray()

    private fun Cursor.toCapturedRow(isVideo: Boolean, uri: Uri): Row {
        val createdAt = createdAtMillis().coerceAtLeast(0L)
        val mime = getString(getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE))
        val item = if (isVideo) {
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
        return Row(item, sameFileKeys(localId = uri.lastPathSegment))
    }

    private fun Cursor.createdAtMillis(): Long {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val taken = getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            if (taken >= 0 && !isNull(taken) && getLong(taken) > 0) return getLong(taken)
        }
        return getLong(getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)) * 1_000L
    }

    /**
     * Reads an added item through whichever provider served it: the photo picker, the
     * documents UI that stands in for it on older devices, or MediaStore itself. Their columns
     * differ, so every one is optional. Returns null when the item can't be read any more.
     */
    private fun readImported(uriString: String): Row? {
        val uri = uriString.toUri()
        return try {
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val mime = cursor.string(COLUMN_MIME_TYPE) ?: resolver.getType(uri) ?: return null
                val createdAt = cursor.importedCreatedAtMillis()
                val item = when {
                    mime.startsWith("video/") -> MediaItem.Video(
                        id = MediaId(uriString),
                        createdAtEpochMillis = createdAt,
                        durationMillis = (cursor.long(COLUMN_DURATION) ?: durationFromFile(uri))
                            .coerceAtLeast(0L),
                        mimeType = mime,
                        origin = MediaOrigin.IMPORTED,
                    )
                    mime.startsWith("image/") -> MediaItem.Photo(
                        id = MediaId(uriString),
                        createdAtEpochMillis = createdAt,
                        mimeType = mime,
                        origin = MediaOrigin.IMPORTED,
                    )
                    else -> return null
                }
                Row(item, cursor.sameFileKeys(localMediaId(uri)))
            }
        } catch (error: SecurityException) {
            Log.w(TAG, "Added item is no longer readable", error)
            null
        } catch (error: IllegalArgumentException) {
            Log.w(TAG, "Added item reference is invalid", error)
            null
        } catch (error: UnsupportedOperationException) {
            Log.w(TAG, "Added item can't be queried", error)
            null
        } catch (error: IllegalStateException) {
            Log.w(TAG, "Added item can't be queried", error)
            null
        }
    }

    private fun Cursor.importedCreatedAtMillis(): Long {
        long(COLUMN_DATE_TAKEN)?.takeIf { it > 0 }?.let { return it }
        long(COLUMN_LAST_MODIFIED)?.takeIf { it > 0 }?.let { return it }
        long(COLUMN_DATE_MODIFIED)?.takeIf { it > 0 }?.let { return it * 1_000L }
        long(COLUMN_DATE_ADDED)?.takeIf { it > 0 }?.let { return it * 1_000L }
        return 0L
    }

    private fun durationFromFile(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (error: RuntimeException) {
            Log.w(TAG, "Couldn't read video duration", error)
            0L
        } finally {
            retriever.release()
        }
    }

    /**
     * Ways to recognise one file behind two different URIs; any shared key is a match. The photo
     * picker hides real file names, so it's matched by MediaStore id or by size plus capture time.
     */
    private fun Cursor.sameFileKeys(localId: String?): Set<String> = buildSet {
        localId?.let { add("id:$it") }
        val size = long(COLUMN_SIZE)?.takeIf { it > 0 } ?: return@buildSet
        long(COLUMN_DATE_TAKEN)?.takeIf { it > 0 }?.let { add("taken:$size|$it") }
        string(COLUMN_DISPLAY_NAME)?.let { add("name:$size|$it") }
    }

    private fun persistReadAccess(uri: Uri) {
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (error: SecurityException) {
            // Not a picker grant (e.g. media Pet Cam owns). Readable now; kept while it stays so.
            Log.i(TAG, "No persistable grant for added item", error)
        }
    }

    private fun releaseReadAccess(uri: Uri) {
        try {
            resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (error: SecurityException) {
            Log.i(TAG, "No persisted grant to release", error)
        }
    }

    private fun Cursor.string(column: String): String? {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getString(index) else null
    }

    private fun Cursor.long(column: String): Long? {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getLong(index) else null
    }

    private fun Uri.isVideoUri(): Boolean =
        toString().startsWith(VIDEOS.toString()) || pathSegments.contains("video")

    /** Persisted URI grants are capped per app (128 before Android 11, 512 since). */
    private fun maxImported(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) MAX_IMPORTED else MAX_IMPORTED_LEGACY

    private data class Row(val item: MediaItem, val keys: Set<String>)

    private companion object {
        const val TAG = "MediaStoreMediaRepo"
        const val APP_PHOTO_FOLDER = "Pictures/PetCam/"
        const val APP_VIDEO_FOLDER = "Movies/PetCam/"
        const val DEFAULT_PHOTO_MIME = "image/jpeg"
        const val DEFAULT_VIDEO_MIME = "video/mp4"
        const val MAX_IMPORTED = 500
        const val MAX_IMPORTED_LEGACY = 120

        // Column names shared by the photo picker, MediaStore and the documents provider.
        const val COLUMN_MIME_TYPE = "mime_type"
        const val COLUMN_DISPLAY_NAME = "_display_name"
        const val COLUMN_SIZE = "_size"
        const val COLUMN_DATE_TAKEN = "datetaken"
        const val COLUMN_DURATION = "duration"
        const val COLUMN_LAST_MODIFIED = "last_modified"
        const val COLUMN_DATE_MODIFIED = "date_modified"
        const val COLUMN_DATE_ADDED = "date_added"

        val IMAGES: Uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val VIDEOS: Uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }
}

/**
 * The MediaStore id behind a URI on this device: a MediaStore URI, a local photo picker URI, or
 * the documents provider URI the picker falls back to on older devices. Null for anything else,
 * such as cloud items in the picker.
 */
internal fun localMediaId(uri: Uri): String? {
    val segments = uri.pathSegments
    val id = when (uri.authority) {
        MediaStore.AUTHORITY -> when {
            segments.firstOrNull()?.startsWith("picker") != true -> uri.lastPathSegment
            LOCAL_PICKER_PROVIDER in segments -> uri.lastPathSegment
            else -> null
        }
        MEDIA_DOCUMENTS_AUTHORITY -> uri.lastPathSegment?.substringAfter(':')
        else -> null
    }
    return id?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
}

private const val LOCAL_PICKER_PROVIDER = "com.android.providers.media.photopicker"
private const val MEDIA_DOCUMENTS_AUTHORITY = "com.android.providers.media.documents"
