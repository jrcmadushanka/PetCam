package com.civdevops.petcam.data.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.net.toUri
import com.civdevops.petcam.core.common.IoDispatcher
import com.civdevops.petcam.core.model.media.MediaItem
import com.civdevops.petcam.core.model.share.QuickShareTarget
import com.civdevops.petcam.domain.repository.ShareRepository
import com.civdevops.petcam.domain.share.ShareFailure
import com.civdevops.petcam.domain.share.ShareLaunchResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sharesheet-first sharing. Intents carry the most specific MIME type, EXTRA_STREAM, ClipData
 * and a temporary read grant for the MediaStore URI; nothing else is exposed.
 */
@Singleton
class AndroidShareRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ShareRepository {

    override suspend fun getAvailableQuickShareTargets(mimeType: String): Set<QuickShareTarget> =
        withContext(ioDispatcher) { QuickShareTargetPackages.available(receivers(mimeType)) }

    override suspend fun launchShare(media: MediaItem, target: QuickShareTarget?): ShareLaunchResult {
        val send = buildSendIntent(media.id.rawValue.toUri(), media.mimeType)
        val intent = if (target == null) {
            Intent.createChooser(send, null).withStreamGrant(send)
        } else {
            val pkg = withContext(ioDispatcher) {
                QuickShareTargetPackages.packageFor(target, receivers(media.mimeType))
            } ?: return ShareLaunchResult.Failed(ShareFailure.NO_SHARE_TARGET)
            send.setPackage(pkg)
        }
        return try {
            // The app context is used deliberately (no Activity leaks into data); a new task
            // is required when starting from it.
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            ShareLaunchResult.Presented
        } catch (error: ActivityNotFoundException) {
            Log.w(TAG, "No activity for share target=$target", error)
            ShareLaunchResult.Failed(ShareFailure.NO_SHARE_TARGET)
        } catch (error: SecurityException) {
            Log.w(TAG, "Share target refused target=$target", error)
            ShareLaunchResult.Failed(ShareFailure.NO_SHARE_TARGET)
        }
    }

    private fun receivers(mimeType: String): Set<String> {
        val probe = Intent(Intent.ACTION_SEND).setType(mimeType)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(probe, 0)
        }
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun Intent.withStreamGrant(send: Intent): Intent = apply {
        clipData = send.clipData
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private companion object {
        const val TAG = "AndroidShareRepository"
    }
}

/** ACTION_SEND for one MediaStore item with a temporary read grant. */
internal fun buildSendIntent(uri: Uri, mimeType: String): Intent =
    Intent(Intent.ACTION_SEND)
        .setType(mimeType)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .apply { clipData = ClipData.newRawUri(null, uri) }
