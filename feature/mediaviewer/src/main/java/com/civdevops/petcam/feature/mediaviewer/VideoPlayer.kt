package com.civdevops.petcam.feature.mediaviewer

import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import com.civdevops.petcam.core.designsystem.component.camera.cameraControlColors
import com.civdevops.petcam.core.ui.formatMediaDuration
import kotlinx.coroutines.delay

internal const val VIDEO_PLAY_PAUSE_TAG = "viewer_video_play_pause"
internal const val VIDEO_SEEK_TAG = "viewer_video_seek"
internal const val VIDEO_ERROR_TAG = "viewer_video_error"
private const val TAG = "VideoPlayer"

/**
 * Lifecycle-safe Media3 playback. The player is released when this leaves composition and
 * paused when the app is backgrounded; position and play state survive rotation.
 */
// resizeWithContentScale/PresentationState are Media3 "unstable" (subject to change) APIs.
@OptIn(UnstableApi::class)
@Composable
internal fun VideoPlayer(uri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var savedPosition by rememberSaveable(uri) { mutableLongStateOf(0L) }
    var savedPlayWhenReady by rememberSaveable(uri) { mutableStateOf(true) }

    val player = remember(uri) {
        // Decoder fallback: if the preferred (often hardware) decoder fails to initialise,
        // try the next one, e.g. the platform software decoder.
        val renderers = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderers).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            seekTo(savedPosition)
            playWhenReady = savedPlayWhenReady
            prepare()
        }
    }

    var isPlaying by remember(player) { mutableStateOf(player.isPlaying) }
    var duration by remember(player) { mutableLongStateOf(0L) }
    var position by remember(player) { mutableLongStateOf(savedPosition) }
    var failed by remember(player) { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(player, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                savedPlayWhenReady = player.playWhenReady
            }

            override fun onPlayerError(error: PlaybackException) {
                // Raw codec details stay in logs; the user gets a recoverable message.
                Log.w(TAG, "Video playback failed: ${error.errorCodeName}", error)
                failed = true
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) failed = false
                if (player.duration > 0) duration = player.duration
                if (state == Player.STATE_ENDED) {
                    player.pause()
                    player.seekTo(0)
                }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        player.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    // Progress ticks only while playing; this drives the UI, not synchronisation.
    LaunchedEffect(player, isPlaying) {
        do {
            position = player.currentPosition
            savedPosition = position
            if (isPlaying) delay(250)
        } while (isPlaying)
    }

    Box(modifier.fillMaxSize()) {
        val presentation = rememberPresentationState(player)
        PlayerSurface(
            player = player,
            modifier = Modifier
                .align(Alignment.Center)
                .resizeWithContentScale(ContentScale.Fit, presentation.videoSizeDp),
        )
        VideoControls(
            isPlaying = isPlaying,
            position = position,
            duration = duration,
            onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
            onSeek = { target ->
                player.seekTo(target)
                position = target
                savedPosition = target
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        if (failed) {
            PlaybackError(
                onRetry = {
                    failed = false
                    player.prepare()
                    player.play()
                },
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun PlaybackError(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colors = cameraControlColors()
    Column(
        modifier
            .background(colors.container, MaterialTheme.shapes.large)
            .padding(24.dp)
            .testTag(VIDEO_ERROR_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.viewer_video_error),
            color = colors.content,
            style = MaterialTheme.typography.titleMedium,
        )
        Button(onClick = onRetry) { Text(stringResource(R.string.viewer_video_retry)) }
    }
}

@Composable
private fun VideoControls(
    isPlaying: Boolean,
    position: Long,
    duration: Long,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = cameraControlColors()
    val seekLabel = stringResource(R.string.viewer_seek)
    val progress = "${formatMediaDuration(position)} / ${formatMediaDuration(duration)}"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.container)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPlayPause, modifier = Modifier.testTag(VIDEO_PLAY_PAUSE_TAG)) {
            Icon(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(if (isPlaying) R.string.viewer_pause else R.string.viewer_play),
                tint = colors.content,
            )
        }
        Slider(
            value = if (duration > 0) position.coerceIn(0, duration).toFloat() else 0f,
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..(duration.coerceAtLeast(1L).toFloat()),
            enabled = duration > 0,
            modifier = Modifier
                .weight(1f)
                .testTag(VIDEO_SEEK_TAG)
                .semantics {
                    contentDescription = seekLabel
                    stateDescription = progress
                },
        )
        Text(
            progress,
            color = colors.content,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
