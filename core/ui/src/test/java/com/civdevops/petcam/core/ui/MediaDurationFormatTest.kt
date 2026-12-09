package com.civdevops.petcam.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaDurationFormatTest {
    @Test
    fun formatsMinutesSecondsAndHours() {
        assertEquals("0:00", formatMediaDuration(0))
        assertEquals("0:05", formatMediaDuration(5_400))
        assertEquals("12:03", formatMediaDuration(723_000))
        assertEquals("1:00:01", formatMediaDuration(3_601_000))
    }

    @Test
    fun negativeDurationReadsAsZero() {
        assertEquals("0:00", formatMediaDuration(-10))
    }
}
