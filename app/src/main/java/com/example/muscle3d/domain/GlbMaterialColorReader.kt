package com.example.muscle3d.domain

import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin reader that extracts glTF 2.0 `materials[*].pbrMetallicRoughness.baseColorFactor`
 * mapped to `(nodeIndex, primitiveIndex)` pairs directly from a GLB binary's JSON chunk.
 *
 * Used by the Editorial 3D renderer so per-template clay tones (`lerp(clay, nativeBase, 0.15)`)
 * can be computed even though Filament Android's `MaterialInstance` exposes `setParameter`
 * without a matching `getParameter`.
 */
object GlbMaterialColorReader {

    /**
     * Packs `(nodeIndex, primitiveIndex)` into a compact primitive-free map key.
     */
    fun packKey(nodeIndex: Int, primitiveIndex: Int): Long =
        (nodeIndex.toLong() shl 32) or (primitiveIndex.toLong() and 0xFFFFFFFFL)

    fun extractNodePrimBaseColors(glbBuffer: ByteBuffer): Map<Long, Int> {
        val dup = glbBuffer.duplicate()
        dup.rewind()
        val size = dup.remaining()
        if (size < GlbParser.HEADER_BYTES + GlbParser.CHUNK_HEADER_BYTES) {
            return emptyMap()
        }
        val header = ByteArray(GlbParser.HEADER_BYTES + GlbParser.CHUNK_HEADER_BYTES)
        dup.get(header)
        val magic = readUInt32LE(header, 0)
        val version = readUInt32LE(header, 4)
        val chunkLength = readUInt32LELong(header, GlbParser.HEADER_BYTES)
        val chunkType = readUInt32LE(header, GlbParser.HEADER_BYTES + 4)
        if (magic != GlbParser.GLB_MAGIC ||
            version != GlbParser.GLB_VERSION_2 ||
            chunkType != GlbParser.CHUNK_TYPE_JSON ||
            chunkLength <= 0L ||
            chunkLength > dup.remaining().toLong()
        ) {
            return emptyMap()
        }
        val jsonBytes = ByteArray(chunkLength.toInt())
        dup.get(jsonBytes)
        val jsonText = String(jsonBytes, StandardCharsets.UTF_8).trim()
        return extractFromJson(jsonText)
    }

    internal fun extractFromJson(jsonText: String): Map<Long, Int> {
        if (jsonText.isEmpty()) return emptyMap()
        val root = try {
            GlbMaterialJsonParser(jsonText).parseRootObject()
        } catch (_: Exception) {
            return emptyMap()
        } ?: return emptyMap()

        val materialColors = extractMaterialBaseColors(root["materials"])
        if (materialColors.isEmpty()) return emptyMap()

        val meshPrimMatIndices = extractMeshPrimMaterialIndices(root["meshes"])
        val nodes = root["nodes"] as? List<*> ?: return emptyMap()

        val result = LinkedHashMap<Long, Int>()
        nodes.forEachIndexed { nodeIndex, nodeEntry ->
            val nodeObj = nodeEntry as? Map<*, *> ?: return@forEachIndexed
            val meshIdx = (nodeObj["mesh"] as? Number)?.toInt() ?: return@forEachIndexed
            val primMats = meshPrimMatIndices.getOrNull(meshIdx) ?: return@forEachIndexed
            primMats.forEachIndexed { primIndex, matIndex ->
                val argb = if (matIndex != null) materialColors.getOrNull(matIndex) else null
                if (argb != null) {
                    result[packKey(nodeIndex, primIndex)] = argb
                }
            }
        }
        return result
    }

    private fun extractMaterialBaseColors(materialsAny: Any?): List<Int?> {
        val list = materialsAny as? List<*> ?: return emptyList()
        return list.map { entry ->
            val matObj = entry as? Map<*, *> ?: return@map null
            val pbr = matObj["pbrMetallicRoughness"] as? Map<*, *> ?: return@map null
            val factor = pbr["baseColorFactor"] as? List<*> ?: return@map null
            if (factor.size < 3) return@map null
            val linR = (factor[0] as? Number)?.toDouble() ?: return@map null
            val linG = (factor[1] as? Number)?.toDouble() ?: return@map null
            val linB = (factor[2] as? Number)?.toDouble() ?: return@map null
            val r = linearToSrgbByte(linR)
            val g = linearToSrgbByte(linG)
            val b = linearToSrgbByte(linB)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    private fun extractMeshPrimMaterialIndices(meshesAny: Any?): List<List<Int?>> {
        val meshes = meshesAny as? List<*> ?: return emptyList()
        return meshes.map { meshEntry ->
            val meshObj = meshEntry as? Map<*, *> ?: return@map emptyList()
            val prims = meshObj["primitives"] as? List<*> ?: return@map emptyList()
            prims.map { primEntry ->
                val primObj = primEntry as? Map<*, *>
                (primObj?.get("material") as? Number)?.toInt()
            }
        }
    }

    private fun linearToSrgbByte(linear: Double): Int {
        val clamped = linear.coerceIn(0.0, 1.0)
        val srgb = if (clamped <= 0.0031308) {
            12.92 * clamped
        } else {
            1.055 * clamped.pow(1.0 / 2.4) - 0.055
        }
        return (srgb * 255.0).roundToInt().coerceIn(0, 255)
    }

    private fun readUInt32LE(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readUInt32LELong(bytes: ByteArray, offset: Int): Long {
        return readUInt32LE(bytes, offset).toLong() and 0xFFFFFFFFL
    }
}

private class GlbMaterialJsonParser(private val src: String) {
    private var pos: Int = 0

    fun parseRootObject(): Map<String, Any?>? {
        skipWhitespace()
        if (pos >= src.length || src[pos] != '{') return null
        val obj = parseObject()
        skipWhitespace()
        if (pos != src.length) return null
        return obj
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected char '${src[pos]}' at $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        skipWhitespace()
        val result = LinkedHashMap<String, Any?>()
        if (peek('}')) {
            pos++
            return result
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            result[key] = parseValue()
            skipWhitespace()
            if (peek(',')) {
                pos++
            } else if (peek('}')) {
                pos++
                return result
            } else {
                throw IllegalArgumentException("Expected ',' or '}' at $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        skipWhitespace()
        val result = ArrayList<Any?>()
        if (peek(']')) {
            pos++
            return result
        }
        while (true) {
            result.add(parseValue())
            skipWhitespace()
            if (peek(',')) {
                pos++
            } else if (peek(']')) {
                pos++
                return result
            } else {
                throw IllegalArgumentException("Expected ',' or ']' at $pos")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < src.length) {
            val ch = src[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (peek('-')) pos++
        while (pos < src.length && src[pos] in '0'..'9') pos++
        var isFloat = false
        if (peek('.')) {
            isFloat = true
            pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
        }
        if (peek('e') || peek('E')) {
            isFloat = true
            pos++
            if (peek('+') || peek('-')) pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
        }
        val token = src.substring(start, pos)
        return if (isFloat) token.toDouble() else token.toLongOrNull() ?: token.toDouble()
    }

    private fun parseLiteral(literal: String, result: Any?): Any? {
        if (!src.startsWith(literal, pos)) throw IllegalArgumentException("Expected $literal")
        pos += literal.length
        return result
    }

    private fun skipWhitespace() {
        while (pos < src.length && src[pos] in charArrayOf(' ', '\t', '\r', '\n')) pos++
    }

    private fun peek(expected: Char): Boolean = pos < src.length && src[pos] == expected

    private fun expect(expected: Char) {
        if (pos >= src.length || src[pos] != expected) {
            throw IllegalArgumentException("Expected '$expected' at $pos")
        }
        pos++
    }
}
