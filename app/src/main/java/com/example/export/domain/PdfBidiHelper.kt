package com.example.export.domain

import androidx.core.text.BidiFormatter
import androidx.core.text.TextDirectionHeuristicsCompat

enum class PdfLayoutAlignment {
    NORMAL,
    OPPOSITE
}

/**
 * Pure-Kotlin / AndroidX helpers for RTL PDF rendering:
 * - BidiFormatter wrapping for mixed Arabic + English/unit/numeric runs
 * - Table column & cell mirroring for RTL pages
 * - Physical alignment resolution against Android StaticLayout direction semantics
 */
object PdfBidiHelper {

    const val RLM: Char = '\u200F'
    const val LRE: Char = '\u202A'
    const val PDF: Char = '\u202C'

    private val rtlFormatter: BidiFormatter by lazy { BidiFormatter.getInstance(true) }

    fun wrapRtlContext(text: String): String {
        if (text.isEmpty()) return text
        return try {
            rtlFormatter.unicodeWrap(text)
        } catch (_: RuntimeException) {
            pureJvmUnicodeWrap(text, forceLtr = false)
        }
    }

    fun wrapLtrRun(text: String): String {
        if (text.isEmpty()) return text
        return try {
            rtlFormatter.unicodeWrap(text, TextDirectionHeuristicsCompat.LTR)
        } catch (_: RuntimeException) {
            pureJvmUnicodeWrap(text, forceLtr = true)
        }
    }

    private fun pureJvmUnicodeWrap(text: String, forceLtr: Boolean): String {
        val isRunRtl = if (forceLtr) false else isFirstStrongRtlOrDefaultRtl(text)
        return if (!isRunRtl) {
            "$RLM$LRE$text$PDF$RLM"
        } else {
            val endsLtr = lastStrongIsLtr(text)
            if (endsLtr) "$text$RLM" else text
        }
    }

    private fun isFirstStrongRtlOrDefaultRtl(text: String): Boolean {
        for (ch in text) {
            when (Character.getDirectionality(ch)) {
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
                Character.DIRECTIONALITY_RIGHT_TO_LEFT,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
            }
        }
        return true
    }

    private fun lastStrongIsLtr(text: String): Boolean {
        for (i in text.length - 1 downTo 0) {
            when (Character.getDirectionality(text[i])) {
                Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return true
                Character.DIRECTIONALITY_RIGHT_TO_LEFT,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return false
            }
        }
        return false
    }

    fun wrapLtrRuns(formatted: String, vararg runs: String): String {
        if (formatted.isEmpty()) return formatted
        var current = formatted
        for (run in runs.distinct()) {
            if (run.isNotEmpty() && run in current) {
                val wrapped = wrapLtrRun(run)
                if (wrapped != run) {
                    current = current.replace(run, wrapped)
                }
            }
        }
        return current
    }

    fun mirrorColumns(
        columns: List<PdfTableColumnSpec>,
        isRtl: Boolean
    ): List<PdfTableColumnSpec> {
        if (!isRtl) return columns
        return columns.asReversed().map { col ->
            col.copy(alignRight = !col.alignRight)
        }
    }

    fun mirrorCells(
        cells: List<PdfTableCell>,
        isRtl: Boolean
    ): List<PdfTableCell> {
        if (!isRtl) return cells
        return cells.asReversed().map { cell ->
            cell.copy(alignRight = !cell.alignRight)
        }
    }

    /**
     * Android's StaticLayout aligns `ALIGN_NORMAL` to the start edge of the paragraph's
     * resolved direction (left when LTR, right when RTL) and `ALIGN_OPPOSITE` to the end edge.
     * This resolves whether `NORMAL` or `OPPOSITE` achieves the desired physical edge.
     */
    fun resolveAlignment(
        isParagraphRtl: Boolean,
        wantPhysicalRight: Boolean
    ): PdfLayoutAlignment {
        return if (wantPhysicalRight == isParagraphRtl) {
            PdfLayoutAlignment.NORMAL
        } else {
            PdfLayoutAlignment.OPPOSITE
        }
    }
}
