package com.example.settings.ui

/**
 * Pure-Kotlin representation of a single JVM/ART stack frame captured by [MainThreadStackSampler].
 * Contains no Android framework types so [StackSampleAggregator] runs in pure-JVM tests.
 */
data class StackSampleFrame(
    val className: String,
    val methodName: String,
    val lineNumber: Int
)

/**
 * Aggregated occurrence count for a formatted stack-sample key inside one tab-switch window.
 */
data class StackSampleKeyCount(
    val key: String,
    val count: Int
) {
    val estimatedMs: Int get() = count * SAMPLE_INTERVAL_MS

    companion object {
        const val SAMPLE_INTERVAL_MS = 10
    }
}

/**
 * Per-switch summary produced by [StackSampleAggregator] for UI display and clipboard export.
 */
data class StackSampleSummary(
    val sampleCount: Int,
    val categorySummary: String,
    val topKeys: List<StackSampleKeyCount>,
    val categoryCounts: Map<String, Int>
)

/**
 * Pure-Kotlin aggregator for main-thread stack samples (zero Android imports).
 */
object StackSampleAggregator {

    const val APP_PACKAGE_PREFIX = "com.example."
    const val NO_APP_FRAME_KEY = "(no app frame)"
    const val MAX_KEY_LENGTH = 160
    const val TOP_KEY_LIMIT = 5

    private val CATEGORY_ORDER = listOf(
        "compose",
        "room/sqlite",
        "classload",
        "view/graphics",
        "coroutines",
        "filament",
        "other"
    )

    fun isIdleStack(frames: List<StackSampleFrame>): Boolean {
        if (frames.isEmpty()) return true
        return frames.any {
            it.className == "android.os.MessageQueue" && it.methodName == "nativePollOnce"
        }
    }

    fun simpleClassName(className: String): String {
        val trimmed = className.trim()
        if (trimmed.isEmpty()) return "Unknown"
        val dotIdx = trimmed.lastIndexOf('.')
        return if (dotIdx >= 0 && dotIdx + 1 < trimmed.length) {
            trimmed.substring(dotIdx + 1)
        } else {
            trimmed
        }
    }

    fun classifyLeafCategory(leafClassName: String): String {
        return when {
            leafClassName.startsWith("androidx.compose.") -> "compose"
            leafClassName.startsWith("androidx.room.") ||
                leafClassName.startsWith("android.database.") -> "room/sqlite"
            leafClassName.startsWith("java.lang.Class") ||
                leafClassName.startsWith("dalvik.system.") ||
                leafClassName.contains("ClassLoader") -> "classload"
            leafClassName.startsWith("android.view.") ||
                leafClassName.startsWith("android.graphics.") -> "view/graphics"
            leafClassName.startsWith("kotlinx.coroutines.") -> "coroutines"
            leafClassName.startsWith("com.google.android.filament.") -> "filament"
            else -> "other"
        }
    }

    fun buildKey(frames: List<StackSampleFrame>): String {
        if (frames.isEmpty()) return NO_APP_FRAME_KEY
        val appFrame = frames.firstOrNull { it.className.startsWith(APP_PACKAGE_PREFIX) }
            ?: return NO_APP_FRAME_KEY
        val leaf = frames[0]
        val above = frames.getOrNull(1)
        val leafPart = "${simpleClassName(leaf.className)}.${leaf.methodName}"
        val appPart = "${simpleClassName(appFrame.className)}.${appFrame.methodName}:${appFrame.lineNumber}"
        val raw = if (above != null) {
            val abovePart = "${simpleClassName(above.className)}.${above.methodName}"
            "$leafPart <- $abovePart <- $appPart"
        } else {
            "$leafPart <- $appPart"
        }
        return if (raw.length > MAX_KEY_LENGTH) raw.substring(0, MAX_KEY_LENGTH) else raw
    }

    fun formatKeyLine(entry: StackSampleKeyCount): String {
        val suffix = " (${entry.count}x, ~${entry.estimatedMs}ms)"
        val maxKeyChars = (MAX_KEY_LENGTH - suffix.length).coerceAtLeast(0)
        val keyPart = if (entry.key.length > maxKeyChars) {
            entry.key.substring(0, maxKeyChars)
        } else {
            entry.key
        }
        return "$keyPart$suffix"
    }

    fun formatCallChain(frames: List<StackSampleFrame>, maxFrames: Int = 3): String {
        val selected = frames
            .asSequence()
            .filter { it.className.startsWith(APP_PACKAGE_PREFIX) }
            .take(maxFrames)
            .map { "${simpleClassName(it.className)}.${it.methodName}:${it.lineNumber}" }
            .toList()
        return if (selected.isEmpty()) "none" else selected.joinToString(" < ")
    }

    fun aggregate(samples: List<List<StackSampleFrame>>): StackSampleSummary {
        val nonEmptySamples = samples.filter { it.isNotEmpty() }
        if (nonEmptySamples.isEmpty()) {
            return StackSampleSummary(
                sampleCount = 0,
                categorySummary = "none",
                topKeys = emptyList(),
                categoryCounts = emptyMap()
            )
        }

        val keyCounts = LinkedHashMap<String, Int>()
        val categoryCounts = LinkedHashMap<String, Int>()

        for (frames in nonEmptySamples) {
            val key = buildKey(frames)
            keyCounts[key] = (keyCounts[key] ?: 0) + 1

            val category = classifyLeafCategory(frames[0].className)
            categoryCounts[category] = (categoryCounts[category] ?: 0) + 1
        }

        val topKeys = keyCounts.entries
            .map { (k, c) -> StackSampleKeyCount(key = k, count = c) }
            .sortedWith(compareByDescending<StackSampleKeyCount> { it.count }.thenBy { it.key })
            .take(TOP_KEY_LIMIT)

        val orderedCategories = categoryCounts.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenBy { CATEGORY_ORDER.indexOf(it.key) }
            )
        val categorySummary = orderedCategories.joinToString(", ") { "${it.key}=${it.value}" }

        return StackSampleSummary(
            sampleCount = nonEmptySamples.size,
            categorySummary = categorySummary,
            topKeys = topKeys,
            categoryCounts = categoryCounts.toMap()
        )
    }
}
