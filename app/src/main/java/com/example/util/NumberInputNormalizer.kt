package com.example.util

/**
 * Pure utility for normalizing non-ASCII numeric input (Arabic-Indic, Extended Arabic-Indic,
 * fullwidth digits, Arabic decimal and comma separators) before parsing numbers.
 */
object NumberInputNormalizer {

    /**
     * Converts Arabic-Indic digits (U+0660..U+0669), Extended Arabic-Indic digits (U+06F0..U+06F9),
     * fullwidth digits (U+FF10..U+FF19), and Arabic decimal separator U+066B ('٫') to ASCII.
     *
     * Comma / grouping rule:
     * - U+060C ('،') always maps to ASCII ',' so each parser treats it identically to ASCII ','.
     * - U+066C ('٬' Arabic thousands separator) is always stripped.
     * - ASCII ',' and '.' are untouched; leading/trailing spaces are trimmed; arbitrary text is untouched-safe.
     */
    fun normalize(input: String): String {
        val trimmed = input.trim { it.isWhitespace() || Character.isSpaceChar(it.code) }
        if (trimmed.isEmpty()) return ""

        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
                in '\uFF10'..'\uFF19' -> sb.append(('0'.code + (ch.code - 0xFF10)).toChar())
                '\u066B' -> sb.append('.')
                '\u060C' -> sb.append(',')
                '\u066C' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseDoubleOrNull(input: String): Double? =
        normalize(input).toDoubleOrNull()

    fun parseFloatOrNull(input: String): Float? =
        normalize(input).toFloatOrNull()

    fun parseIntOrNull(input: String): Int? =
        normalize(input).toIntOrNull()

    fun parseLongOrNull(input: String): Long? =
        normalize(input).toLongOrNull()
}
