package com.example.muscle3d.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure JVM unit tests for [ExerciseAnimationTestLogic.kt].
 */
class ExerciseAnimationTestLogicTest {

    @Test
    fun wrapAnimationTimeWrapsWithinDuration() {
        assertEquals(0f, wrapAnimationTime(0f, 2f), 0.0001f)
        assertEquals(0.5f, wrapAnimationTime(2.5f, 2f), 0.0001f)
        assertEquals(0f, wrapAnimationTime(4f, 2f), 0.0001f)
        assertEquals(1.5f, wrapAnimationTime(-0.5f, 2f), 0.0001f)
        assertEquals(0f, wrapAnimationTime(1.5f, 0f), 0.0001f)
        assertEquals(0f, wrapAnimationTime(1.5f, -1f), 0.0001f)
        assertEquals(0f, wrapAnimationTime(Float.NaN, 2f), 0.0001f)
        assertEquals(0f, wrapAnimationTime(Float.POSITIVE_INFINITY, 2f), 0.0001f)
        assertEquals(0f, wrapAnimationTime(1f, Float.NaN), 0.0001f)
    }

    @Test
    fun frameTrackerComputesAvgAndWorstOver120Frames() {
        val tracker = FrameIntervalTracker(maxSamples = 120)
        assertEquals(0, tracker.stats().sampleCount)
        assertEquals(0f, tracker.recordFrame(1_000_000_000L), 0.0001f)
        assertEquals(0, tracker.stats().sampleCount)

        // First recorded interval is a huge spike (100 ms) that must be evicted once >120 intervals exist.
        val spikeDt = tracker.recordFrame(1_100_000_000L)
        assertEquals(0.1f, spikeDt, 0.0001f)
        assertEquals(100.0, tracker.stats().worstMs, 0.001)

        var ts = 1_100_000_000L
        repeat(120) {
            ts += 16_000_000L
            tracker.recordFrame(ts)
        }
        val stats = tracker.stats()
        assertEquals(120, stats.sampleCount)
        assertEquals(16.0, stats.avgMs, 0.001)
        assertEquals(16.0, stats.worstMs, 0.001)
    }

    @Test
    fun frameTrackerResetSkipsPauseGapAndNonIncreasingTimestamps() {
        val tracker = FrameIntervalTracker(maxSamples = 120)
        tracker.recordFrame(100_000_000L)
        tracker.recordFrame(120_000_000L)
        tracker.resetLastTimestamp()

        // 5-second pause gap must not be recorded as a frame interval.
        assertEquals(0f, tracker.recordFrame(5_120_000_000L), 0.0001f)
        assertEquals(0f, tracker.recordFrame(5_100_000_000L), 0.0001f)
        val dt = tracker.recordFrame(5_110_000_000L)
        assertEquals(0.01f, dt, 0.0001f)

        val stats = tracker.stats()
        assertEquals(2, stats.sampleCount)
        assertEquals(15.0, stats.avgMs, 0.001)
        assertEquals(20.0, stats.worstMs, 0.001)
    }

    @Test
    fun collectMeshNamesExtractsAllRegionArraysAndHandlesEscapes() {
        val json = """
            {
              "version": 1,
              "meta": { "nested": ["should_ignore"] },
              "regions": {
                "CHEST": ["Pec major.l", "Pec \"quoted\".r"],
                "EMPTY": [],
                "ABS": ["Rectus.l", "Rectus.r"]
              },
              "trailing": ["also_ignored"]
            }
        """.trimIndent()
        val names = collectMeshNamesFromRegionsJson(json)
        assertEquals(
            listOf("Pec major.l", "Pec \"quoted\".r", "Rectus.l", "Rectus.r"),
            names
        )
    }

    @Test
    fun collectMeshNamesReturnsEmptyOnMissingOrInvalidJson() {
        assertTrue(collectMeshNamesFromRegionsJson("").isEmpty())
        assertTrue(collectMeshNamesFromRegionsJson("{}").isEmpty())
        assertTrue(collectMeshNamesFromRegionsJson("{\"other\": [\"a\"]}").isEmpty())
        assertTrue(collectMeshNamesFromRegionsJson("{\"regions\": ").isEmpty())
        assertTrue(collectMeshNamesFromRegionsJson("not json").isEmpty())
    }

    @Test
    fun collectMeshNamesParsesProjectAssetFile() {
        val candidates = listOf(
            File("app/src/main/assets/models/muscle3d_mesh_map.json"),
            File("src/main/assets/models/muscle3d_mesh_map.json")
        )
        val file = candidates.first { it.isFile }
        val names = collectMeshNamesFromRegionsJson(file.readText(Charsets.UTF_8))
        assertTrue("Expected project mesh map to contain names", names.isNotEmpty())
        assertTrue(names.contains("Rectus abdominis muscle.l"))
        assertTrue(names.contains("(Abdominal part of pectoralis major muscle).l"))
    }

    @Test
    fun defaultEyePositionMatchesSphericalFormula() {
        val state = ExerciseAnimCameraMath.reset()
        val eye = ExerciseAnimCameraMath.computeEyePosition(state)
        assertEquals(0.0, eye.x, 1e-9)
        assertEquals(2.7 * sin(0.12), eye.y, 1e-9)
        assertEquals(2.7 * cos(0.12), eye.z, 1e-9)
    }

    @Test
    fun orbitDirectionAndPitchClampMatchReference() {
        val start = ExerciseAnimCameraMath.reset()
        val orbited = ExerciseAnimCameraMath.applyOrbit(start, distanceX = 100f, distanceY = 50f)
        assertEquals(start.yaw - 100.0 * 0.0085, orbited.yaw, 1e-9)
        assertEquals(start.pitch + 50.0 * 0.0085, orbited.pitch, 1e-9)

        val clampedHigh = ExerciseAnimCameraMath.applyOrbit(start, distanceX = 0f, distanceY = 10_000f)
        assertEquals(1.43, clampedHigh.pitch, 1e-9)
        val clampedLow = ExerciseAnimCameraMath.applyOrbit(start, distanceX = 0f, distanceY = -10_000f)
        assertEquals(-1.43, clampedLow.pitch, 1e-9)
    }

    @Test
    fun zoomClampsDistanceAndIgnoresInvalidFactors() {
        val start = ExerciseAnimCameraMath.reset()
        assertEquals(1.15, ExerciseAnimCameraMath.applyZoom(start, 100f).distance, 1e-9)
        assertEquals(6.5, ExerciseAnimCameraMath.applyZoom(start, 0.01f).distance, 1e-9)
        assertEquals(start.distance / 2.0, ExerciseAnimCameraMath.applyZoom(start, 2f).distance, 1e-9)
        assertEquals(start.distance, ExerciseAnimCameraMath.applyZoom(start, 0f).distance, 1e-9)
        assertEquals(start.distance, ExerciseAnimCameraMath.applyZoom(start, -1f).distance, 1e-9)
        assertEquals(start.distance, ExerciseAnimCameraMath.applyZoom(start, Float.NaN).distance, 1e-9)
        assertEquals(start.distance, ExerciseAnimCameraMath.applyZoom(start, Float.POSITIVE_INFINITY).distance, 1e-9)
    }

    @Test
    fun resetRestoresDefaultPoseAndTarget() {
        val modified = ExerciseAnimCameraState(
            yaw = 1.2,
            pitch = -0.8,
            distance = 4.5,
            target = com.example.muscle3d.domain.CameraTarget(0.3, -0.2, 0.1)
        )
        val eyeModified = ExerciseAnimCameraMath.computeEyePosition(modified)
        assertTrue(eyeModified.x != 0.0)

        val reset = ExerciseAnimCameraMath.reset()
        assertEquals(0.0, reset.yaw, 1e-9)
        assertEquals(0.12, reset.pitch, 1e-9)
        assertEquals(2.7, reset.distance, 1e-9)
        assertEquals(0.0, reset.target.x, 1e-9)
        assertEquals(0.0, reset.target.y, 1e-9)
        assertEquals(0.0, reset.target.z, 1e-9)
    }
}
