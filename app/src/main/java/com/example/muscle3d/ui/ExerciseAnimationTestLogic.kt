package com.example.muscle3d.ui

/**
 * Pure Kotlin helpers for the Diagnostics exercise animation test screen.
 * Contains no Android framework dependencies so it can be unit tested on the plain JVM.
 */
data class FrameIntervalStats(
    val sampleCount: Int = 0,
    val avgMs: Double = 0.0,
    val worstMs: Double = 0.0
)

/**
 * Wraps [timeSeconds] into `[0f, durationSeconds)`. Returns `0f` for non-finite or non-positive inputs.
 */
fun wrapAnimationTime(timeSeconds: Float, durationSeconds: Float): Float {
    if (!timeSeconds.isFinite() || !durationSeconds.isFinite() || durationSeconds <= 0f) {
        return 0f
    }
    val mod = timeSeconds % durationSeconds
    return when {
        mod < 0f -> (mod + durationSeconds).let { if (it >= durationSeconds) 0f else it }
        mod >= durationSeconds -> 0f
        else -> mod
    }
}

/**
 * Tracks frame-to-frame intervals over the most recent [maxSamples] frames.
 */
class FrameIntervalTracker(private val maxSamples: Int = 120) {
    private val intervalsMs = ArrayDeque<Double>(maxSamples.coerceAtLeast(1))
    private var lastFrameNanos: Long? = null

    init {
        require(maxSamples > 0) { "maxSamples must be positive" }
    }

    /**
     * Records a frame timestamp in nanoseconds. Returns the delta in seconds for animation
     * advancement, or `0f` on the first frame after start/resume or on a non-increasing timestamp.
     */
    fun recordFrame(frameTimeNanos: Long): Float {
        val prev = lastFrameNanos
        lastFrameNanos = frameTimeNanos
        if (prev == null || frameTimeNanos <= prev) return 0f
        val deltaNanos = frameTimeNanos - prev
        val intervalMs = deltaNanos / 1_000_000.0
        if (intervalsMs.size == maxSamples) {
            intervalsMs.removeFirst()
        }
        intervalsMs.addLast(intervalMs)
        return (deltaNanos / 1_000_000_000.0).toFloat()
    }

    fun resetLastTimestamp() {
        lastFrameNanos = null
    }

    fun stats(): FrameIntervalStats {
        if (intervalsMs.isEmpty()) return FrameIntervalStats()
        var sum = 0.0
        var worst = 0.0
        for (value in intervalsMs) {
            sum += value
            if (value > worst) worst = value
        }
        return FrameIntervalStats(
            sampleCount = intervalsMs.size,
            avgMs = sum / intervalsMs.size,
            worstMs = worst
        )
    }
}

/**
 * Extracts all exact mesh node names from the arrays inside the top-level `"regions"` object
 * of `muscle3d_mesh_map.json`. Returns an empty list on missing `"regions"` or invalid JSON.
 */
fun collectMeshNamesFromRegionsJson(jsonText: String): List<String> {
    val parser = RegionsJsonScanner(jsonText)
    return parser.parseRegionsMeshNames()
}

private class RegionsJsonScanner(private val src: String) {
    private var pos = 0

    fun parseRegionsMeshNames(): List<String> {
        skipWhitespace()
        if (!consume('{')) return emptyList()
        val result = ArrayList<String>()
        skipWhitespace()
        if (peek() == '}') return emptyList()
        while (pos < src.length) {
            val key = readString() ?: return emptyList()
            skipWhitespace()
            if (!consume(':')) return emptyList()
            skipWhitespace()
            if (key == "regions" && peek() == '{') {
                readRegionsObject(result) ?: return emptyList()
            } else {
                if (!skipValue()) return emptyList()
            }
            skipWhitespace()
            if (consume('}')) return result
            if (!consume(',')) return emptyList()
            skipWhitespace()
        }
        return emptyList()
    }

    private fun readRegionsObject(out: MutableList<String>): Boolean? {
        if (!consume('{')) return null
        skipWhitespace()
        if (consume('}')) return true
        while (pos < src.length) {
            readString() ?: return null
            skipWhitespace()
            if (!consume(':')) return null
            skipWhitespace()
            if (peek() == '[') {
                if (!readStringArray(out)) return null
            } else {
                if (!skipValue()) return null
            }
            skipWhitespace()
            if (consume('}')) return true
            if (!consume(',')) return null
            skipWhitespace()
        }
        return null
    }

    private fun readStringArray(out: MutableList<String>): Boolean {
        if (!consume('[')) return false
        skipWhitespace()
        if (consume(']')) return true
        while (pos < src.length) {
            if (peek() == '"') {
                val item = readString() ?: return false
                out.add(item)
            } else {
                if (!skipValue()) return false
            }
            skipWhitespace()
            if (consume(']')) return true
            if (!consume(',')) return false
            skipWhitespace()
        }
        return false
    }

    private fun skipValue(): Boolean {
        skipWhitespace()
        return when (peek()) {
            '"' -> readString() != null
            '{' -> skipContainer('{', '}')
            '[' -> skipContainer('[', ']')
            't' -> consumeLiteral("true")
            'f' -> consumeLiteral("false")
            'n' -> consumeLiteral("null")
            '-', in '0'..'9' -> skipNumber()
            else -> false
        }
    }

    private fun skipContainer(open: Char, close: Char): Boolean {
        if (!consume(open)) return false
        var depth = 1
        while (pos < src.length && depth > 0) {
            when (val ch = src[pos]) {
                '"' -> if (readString() == null) return false
                open -> { depth++; pos++ }
                close -> { depth--; pos++ }
                else -> pos++
            }
        }
        return depth == 0
    }

    private fun readString(): String? {
        if (!consume('"')) return null
        val sb = StringBuilder()
        while (pos < src.length) {
            val ch = src[pos++]
            if (ch == '"') return sb.toString()
            if (ch == '\\') {
                if (pos >= src.length) return null
                when (val esc = src[pos++]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (pos + 4 > src.length) return null
                        val code = src.substring(pos, pos + 4).toIntOrNull(16) ?: return null
                        sb.append(code.toChar())
                        pos += 4
                    }
                    else -> return null
                }
            } else {
                sb.append(ch)
            }
        }
        return null
    }

    private fun skipNumber(): Boolean {
        val start = pos
        while (pos < src.length && src[pos] in "-+.eE0123456789") pos++
        return pos > start
    }

    private fun consumeLiteral(lit: String): Boolean {
        if (!src.startsWith(lit, pos)) return false
        pos += lit.length
        return true
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos].isWhitespace()) pos++
    }

    private fun peek(): Char? = if (pos < src.length) src[pos] else null

    private fun consume(expected: Char): Boolean {
        if (pos < src.length && src[pos] == expected) {
            pos++
            return true
        }
        return false
    }
}
