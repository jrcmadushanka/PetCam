package com.civdevops.petcam.core.ui

/** Media duration as `m:ss`, or `h:mm:ss` from one hour. Negative input reads as zero. */
fun formatMediaDuration(durationMillis: Long): String {
    val total = durationMillis.coerceAtLeast(0) / 1_000
    val hours = total / 3_600
    val minutes = (total % 3_600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
