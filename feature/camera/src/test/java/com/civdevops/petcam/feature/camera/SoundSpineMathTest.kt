package com.civdevops.petcam.feature.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundSpineMathTest {
    @Test
    fun virtualIndicesWrapBothWays() {
        assertEquals(2, soundWheelIndex(-1, 3))
        assertEquals(0, soundWheelIndex(3, 3))
    }

    @Test
    fun initialIndexSelectsRequestedSoundAcrossCatalogueSizes() {
        for (count in listOf(1, 2, 3, 7, 101, 20_001)) {
            for (index in 0 until count) {
                val virtual = initialSoundWheelIndex(index, count)
                assertTrue(virtual in 0 until soundWheelCount(count))
                assertEquals(index, soundWheelIndex(virtual, count))
            }
        }
    }

    @Test
    fun nearestIndexNeverCrossesVirtualBounds() {
        for (count in listOf(1, 2, 7, 101)) {
            for (current in listOf(0, soundWheelCount(count) / 2, soundWheelCount(count) - 1)) {
                for (sound in 0 until count) {
                    val target = nearestSoundWheelIndex(current, sound, count)
                    assertTrue(target in 0 until soundWheelCount(count))
                    assertEquals(sound, soundWheelIndex(target, count))
                }
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyCatalogueIsRejectedByMath() { soundWheelIndex(0, 0) }

    @Test
    fun durationIsStableAtBoundaries() {
        assertEquals("00:00", formatRecordingDuration(-1))
        assertEquals("00:59", formatRecordingDuration(59_999))
        assertEquals("01:00", formatRecordingDuration(60_000))
        assertEquals("60:00", formatRecordingDuration(3_600_000))
    }
}
