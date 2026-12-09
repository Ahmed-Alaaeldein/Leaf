package com.example.util

/**
 * Pure utility for normalizing non-ASCII numeric input (Arabic-Indic, Extended Arabic-Indic,
 * fullwidth digits, Arabic decimal and comma separators) before parsing floating-point numbers.
 */
object NumberInputNormalizer {

    /**
     * Converts Arabic-Indic digits (U+0660..U+0669), Extended Arabic-Indic digits (U+06F0..U+06F9),
     * fullwidth digits (U+FF10..U+FF19), and Arabic decimal separator U+066B ('٫') to ASCII.
     *
     * Comma rule:
     * - U+060C ('،') and U+066C ('٬') map to ',' only when [preserveCommaAsDecimal] is true
     *   (for parsers that already convert ',' -> '.'); otherwise they are stripped as grouping.
     * - Leading/trailing spaces are trimmed; arbitrary non-numeric text is returned unchanged-safe.
     */
    fun normalize(input: String, preserveCommaAsDecimal: Boolean = false): String {
        val trimmed = input.trim { it.isWhitespace() || Character.isSpaceChar(it.code) }
        if (trimmed.isEmpty()) return ""

        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
                in '\uFF10'..'\uFF19' -> sb.append(('0'.code + (ch.code - 0xFF10)).toChar())
                '\u066B' -> sb.append('.')
                '\u060C', '\u066C' -> if (preserveCommaAsDecimal) sb.append(',')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseDoubleOrNull(input: String, preserveCommaAsDecimal: Boolean = false): Double? =
        normalize(input, preserveCommaAsDecimal).toDoubleOrNull()

    fun parseFloatOrNull(input: String, preserveCommaAsDecimal: Boolean = false): Float? =
        normalize(input, preserveCommaAsDecimal).toFloatOrNull()
}
