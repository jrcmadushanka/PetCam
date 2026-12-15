package com.civdevops.petcam.feature.mediaviewer

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 5f
private const val DOUBLE_TAP_SCALE = 2.5f

/**
 * Photo with pinch-zoom, pan and double-tap zoom. Decodes at twice the viewport (not full
 * resolution) so zooming stays sharp without unbounded bitmap memory.
 */
@Composable
internal fun ZoomableImage(model: String, contentDescription: String, modifier: Modifier = Modifier) {
    var scale by rememberSaveable(model) { mutableFloatStateOf(MIN_SCALE) }
    var offsetX by rememberSaveable(model) { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable(model) { mutableFloatStateOf(0f) }
    val context = LocalContext.current

    BoxWithConstraints(modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        fun clamp(newScale: Float, x: Float, y: Float) {
            scale = newScale.coerceIn(MIN_SCALE, MAX_SCALE)
            val maxX = (widthPx * (scale - 1f)) / 2f
            val maxY = (heightPx * (scale - 1f)) / 2f
            offsetX = x.coerceIn(-maxX, maxX)
            offsetY = y.coerceIn(-maxY, maxY)
        }
        val request = ImageRequest.Builder(context)
            .data(model)
            .size(Size(constraints.maxWidth * 2, constraints.maxHeight * 2))
            .build()
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .semantics { this.contentDescription = contentDescription }
                .pointerInput(model) {
                    detectTapGestures(onDoubleTap = { tap ->
                        if (scale > MIN_SCALE) {
                            clamp(MIN_SCALE, 0f, 0f)
                        } else {
                            // Zoom toward the tapped point.
                            val dx = (widthPx / 2f - tap.x) * (DOUBLE_TAP_SCALE - 1f)
                            val dy = (heightPx / 2f - tap.y) * (DOUBLE_TAP_SCALE - 1f)
                            clamp(DOUBLE_TAP_SCALE, dx, dy)
                        }
                    })
                }
                .pointerInput(model) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            val pinching = event.changes.count { it.pressed } > 1
                            // At 1x a one-finger drag belongs to the pager (swipe to next item).
                            if (pinching || scale > MIN_SCALE) {
                                clamp(scale * event.calculateZoom(), offsetX + event.calculatePan().x, offsetY + event.calculatePan().y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                },
        )
    }
}
