package com.civdevops.petcam.data.audio.catalog

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.civdevops.petcam.data.audio.generated.GeneratedBundledPetSounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Every bundled file must decode in the same engine the app plays it with, and report a real
 * duration (the duration reader silently falls back to 5 s when a file can't be read).
 */
@RunWith(AndroidJUnit4::class)
class BundledSoundPlaybackTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val sounds = GeneratedBundledPetSounds.entries

    @Test
    fun everyBundledSoundLoadsAndPlaysInSoundPool() {
        val pool = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        val statuses = ConcurrentHashMap<Int, Int>()
        val loaded = CountDownLatch(sounds.size)
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            statuses[sampleId] = status
            loaded.countDown()
        }
        try {
            val samples = sounds.associateBy { pool.load(context, it.rawResourceId, 1) }

            assertTrue("timed out loading sounds", loaded.await(60, TimeUnit.SECONDS))
            val failedToLoad = samples.filter { (id, _) -> statuses[id] != 0 }.values.map { it.assetKey }
            assertEquals("failed to decode", emptyList<String>(), failedToLoad)

            // Muted playback: a stream id of 0 means the engine refused to play the sample.
            val failedToPlay = samples.filter { (id, _) -> pool.play(id, 0f, 0f, 1, 0, 1f) == 0 }
                .values.map { it.assetKey }
            assertEquals("failed to play", emptyList<String>(), failedToPlay)
        } finally {
            pool.release()
        }
    }

    @Test
    fun everyBundledSoundHasAShortRealDuration() {
        val reader = BundledAudioDurationReader(context)
        val outOfRange = sounds.associate { it.assetKey to reader.readMillis(it.rawResourceId) }
            .filterValues { it !in 50L..3_500L }
        assertEquals("durations outside 50 ms..3.5 s (5000 = unreadable)", emptyMap<String, Long>(), outOfRange)
    }

    @Test
    fun starterPackHasEveryCategoryAndTwentyEightSounds() {
        assertEquals(28, sounds.size)
        assertEquals(
            setOf("dogs", "cats", "whistles", "toys", "other"),
            sounds.map { it.category }.toSet(),
        )
    }
}
