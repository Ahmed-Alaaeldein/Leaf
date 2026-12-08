package com.example.settings.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StackSampleAggregatorTest {

    @Test
    fun buildsKeyWithLeafAboveAndAppFrame() {
        val sample = listOf(
            StackSampleFrame("androidx.compose.runtime.ComposerImpl", "doCompose", 120),
            StackSampleFrame("androidx.compose.ui.platform.AndroidComposeView", "measureAndLayout", 88),
            StackSampleFrame("com.example.diary.DiaryScreenKt", "DiaryScreen", 42)
        )
        val summary = StackSampleAggregator.aggregate(listOf(sample))
        assertEquals(1, summary.sampleCount)
        assertEquals(1, summary.topKeys.size)
        assertEquals(
            "ComposerImpl.doCompose <- AndroidComposeView.measureAndLayout <- DiaryScreenKt.DiaryScreen:42",
            summary.topKeys[0].key
        )
        assertEquals(1, summary.topKeys[0].count)
        assertEquals(10, summary.topKeys[0].estimatedMs)
    }

    @Test
    fun returnsNoAppFrameWhenAbsent() {
        val sample = listOf(
            StackSampleFrame("android.view.Choreographer", "doFrame", 500),
            StackSampleFrame("android.os.Handler", "handleCallback", 90)
        )
        val summary = StackSampleAggregator.aggregate(listOf(sample))
        assertEquals(1, summary.sampleCount)
        assertEquals("(no app frame)", summary.topKeys[0].key)
    }

    @Test
    fun ranksTop5DescendingAndBreaksTiesByKey() {
        fun sampleNamed(method: String) = listOf(
            StackSampleFrame("com.example.Alpha", method, 10),
            StackSampleFrame("com.example.Caller", "run", 20)
        )
        val samples = mutableListOf<List<StackSampleFrame>>()
        repeat(4) { samples.add(sampleNamed("zebra")) }
        repeat(3) { samples.add(sampleNamed("delta")) }
        repeat(2) { samples.add(sampleNamed("charlie")) }
        repeat(2) { samples.add(sampleNamed("alpha")) }
        repeat(2) { samples.add(sampleNamed("bravo")) }
        samples.add(sampleNamed("omega"))

        val summary = StackSampleAggregator.aggregate(samples)
        assertEquals(14, summary.sampleCount)
        assertEquals(5, summary.topKeys.size)
        assertEquals(
            listOf(
                "Alpha.zebra <- Caller.run <- Alpha.zebra:10" to 4,
                "Alpha.delta <- Caller.run <- Alpha.delta:10" to 3,
                "Alpha.alpha <- Caller.run <- Alpha.alpha:10" to 2,
                "Alpha.bravo <- Caller.run <- Alpha.bravo:10" to 2,
                "Alpha.charlie <- Caller.run <- Alpha.charlie:10" to 2
            ),
            summary.topKeys.map { it.key to it.count }
        )
    }

    @Test
    fun bucketsCategoriesByLeafPackage() {
        val samples = listOf(
            listOf(StackSampleFrame("androidx.compose.runtime.SlotTable", "write", 1)),
            listOf(StackSampleFrame("androidx.room.RoomDatabase", "query", 2)),
            listOf(StackSampleFrame("android.database.sqlite.SQLiteConnection", "execute", 3)),
            listOf(StackSampleFrame("dalvik.system.PathClassLoader", "findClass", 4)),
            listOf(StackSampleFrame("java.lang.Class", "forName", 5)),
            listOf(StackSampleFrame("com.example.CustomClassLoader", "load", 6)),
            listOf(StackSampleFrame("android.view.View", "measure", 7)),
            listOf(StackSampleFrame("android.graphics.Canvas", "drawRect", 8)),
            listOf(StackSampleFrame("kotlinx.coroutines.DispatchedTask", "run", 9)),
            listOf(StackSampleFrame("com.google.android.filament.Engine", "nCreate", 10)),
            listOf(StackSampleFrame("com.example.workouts.BodyMap", "build", 11))
        )

        val summary = StackSampleAggregator.aggregate(samples)
        assertEquals(11, summary.sampleCount)
        assertEquals(1, summary.categoryCounts["compose"])
        assertEquals(2, summary.categoryCounts["room/sqlite"])
        assertEquals(3, summary.categoryCounts["classload"])
        assertEquals(2, summary.categoryCounts["view/graphics"])
        assertEquals(1, summary.categoryCounts["coroutines"])
        assertEquals(1, summary.categoryCounts["filament"])
        assertEquals(1, summary.categoryCounts["other"])
        assertTrue(summary.categorySummary.contains("classload=3"))
        assertTrue(summary.categorySummary.contains("room/sqlite=2"))
    }

    @Test
    fun capsFormattedKeysAndLinesAt160Chars() {
        val veryLongClass = "com.example." + "VeryLongClassNameComponent".repeat(5)
        val veryLongMethod = "veryLongMethodName" + "Suffix".repeat(10)
        val sample = listOf(
            StackSampleFrame(veryLongClass, veryLongMethod, 100),
            StackSampleFrame(veryLongClass, "callerMethod", 200),
            StackSampleFrame(veryLongClass, "entryPoint", 300)
        )
        val summary = StackSampleAggregator.aggregate(listOf(sample))
        val entry = summary.topKeys.single()
        assertTrue("Key exceeded 160 chars: ${entry.key.length}", entry.key.length <= 160)
        val line = StackSampleAggregator.formatKeyLine(entry)
        assertTrue("Line exceeded 160 chars: ${line.length}", line.length <= 160)
        assertTrue(line.endsWith("(1x, ~10ms)"))
    }

    @Test
    fun handlesEmptyInputSafely() {
        val summary = StackSampleAggregator.aggregate(emptyList())
        assertEquals(0, summary.sampleCount)
        assertEquals("none", summary.categorySummary)
        assertTrue(summary.topKeys.isEmpty())
        assertTrue(summary.categoryCounts.isEmpty())
    }

    @Test
    fun ignoresIdleNativePollOnceSamples() {
        val idle = listOf(
            StackSampleFrame("android.os.MessageQueue", "nativePollOnce", -2),
            StackSampleFrame("android.os.MessageQueue", "next", 335),
            StackSampleFrame("android.os.Looper", "loopOnce", 160)
        )
        val busy = listOf(
            StackSampleFrame("com.example.foods.FoodsViewModel", "load", 55),
            StackSampleFrame("kotlinx.coroutines.DispatchedTask", "run", 100)
        )
        assertTrue(StackSampleAggregator.isIdleStack(idle))
        assertFalse(StackSampleAggregator.isIdleStack(busy))
    }

    @Test
    fun formatsCallChainFirst3ExampleFrames() {
        val frames = listOf(
            StackSampleFrame("androidx.compose.runtime.ComposerImpl", "doCompose", 12),
            StackSampleFrame("com.example.muscle3d.ui.FilamentMuscleSession", "<init>", 665),
            StackSampleFrame("kotlin.coroutines.jvm.internal.BaseContinuationImpl", "resumeWith", 33),
            StackSampleFrame("com.example.muscle3d.ui.FilamentMuscleViewportFactory\$Render\$2", "invokeSuspend", 362),
            StackSampleFrame("com.example.workouts.ui.WorkoutsScreenKt", "MuscleMap3dSection", 1496),
            StackSampleFrame("com.example.ui.MainScreenKt", "MainScreen", 843)
        )
        assertEquals(
            "FilamentMuscleSession.<init>:665 < FilamentMuscleViewportFactory\$Render\$2.invokeSuspend:362 < WorkoutsScreenKt.MuscleMap3dSection:1496",
            StackSampleAggregator.formatCallChain(frames, maxFrames = 3)
        )
        assertEquals(
            "none",
            StackSampleAggregator.formatCallChain(
                listOf(StackSampleFrame("android.view.Choreographer", "doFrame", 10))
            )
        )
    }
}
