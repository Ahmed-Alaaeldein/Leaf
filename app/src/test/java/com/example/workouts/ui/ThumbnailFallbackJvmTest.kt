package com.example.workouts.ui

import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException

class ThumbnailFallbackJvmTest {

    @Test
    fun frameAttemptsOrderIsZeroSyncThenMinusOne() {
        val attempts = orderedVideoFrameAttempts()
        assertEquals(2, attempts.size)
        assertEquals(VideoFrameAttempt(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC), attempts[0])
        assertEquals(VideoFrameAttempt(-1L, null), attempts[1])
    }

    @Test
    fun tryFrameAttemptsStopsOnFirstSuccess() {
        val calls = mutableListOf<VideoFrameAttempt>()
        val result = tryVideoFrameAttempts(orderedVideoFrameAttempts()) { attempt ->
            calls.add(attempt)
            "first_frame"
        }
        assertEquals("first_frame", result)
        assertEquals(1, calls.size)
        assertEquals(0L, calls[0].timeUs)
    }

    @Test
    fun tryFrameAttemptsFallsBackToMinusOne() {
        val calls = mutableListOf<VideoFrameAttempt>()
        val result = tryVideoFrameAttempts(orderedVideoFrameAttempts()) { attempt ->
            calls.add(attempt)
            if (attempt.timeUs == -1L) "fallback_frame" else null
        }
        assertEquals("fallback_frame", result)
        assertEquals(2, calls.size)
        assertEquals(0L, calls[0].timeUs)
        assertEquals(MediaMetadataRetriever.OPTION_CLOSEST_SYNC, calls[0].option)
        assertEquals(-1L, calls[1].timeUs)
        assertNull(calls[1].option)
    }

    @Test
    fun extractFrameFailsWithNullDecodeAndReleases() {
        val calls = mutableListOf<VideoFrameAttempt>()
        var released = 0
        val reasons = mutableListOf<String>()

        val result = extractVideoFrameWithFallback<String>(
            openSource = {},
            frameAt = { attempt ->
                calls.add(attempt)
                null
            },
            releaseSource = { released++ },
            onFailure = { reasons.add(it) }
        )

        assertNull(result)
        assertEquals(2, calls.size)
        assertEquals(1, released)
        assertEquals(listOf("NullDecodeResult"), reasons)
    }

    @Test
    fun extractFrameLogsFileNotFoundAndReleasesSource() {
        var released = 0
        val reasons = mutableListOf<String>()

        val result = extractVideoFrameWithFallback<String>(
            openSource = { throw FileNotFoundException("missing.mp4") },
            frameAt = { "unexpected" },
            releaseSource = { released++ },
            onFailure = { reasons.add(it) }
        )

        assertNull(result)
        assertEquals(1, released)
        assertEquals(listOf("FileNotFound"), reasons)
    }

    @Test
    fun thumbnailCacheLogsFailureOncePerKeyAndFile() {
        val logs = mutableListOf<Pair<String, String>>()
        val cache = ThumbnailCache(
            dispatcher = Dispatchers.Unconfined,
            logger = { tag, msg -> logs.add(tag to msg) }
        )

        cache.logFailureOnce("GIFSET:0001", "0001.mp4", "FileNotFound")
        cache.logFailureOnce("GIFSET:0001", "0001.mp4", "FileNotFound")
        cache.logFailureOnce("GIFSET:0002", "0002.mp4", "NullDecodeResult")

        assertEquals(2, logs.size)
        assertTrue(logs.all { it.first == "ExerciseMedia" })
        assertEquals("key=GIFSET:0001 file=0001.mp4 reason=FileNotFound", logs[0].second)
        assertEquals("key=GIFSET:0002 file=0002.mp4 reason=NullDecodeResult", logs[1].second)
    }
}
