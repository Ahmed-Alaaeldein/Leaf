package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MainNavigationRailEdgeTest {

    @Test
    fun railEdgeXStartEdgeCoordinates() {
        val width = 80f
        val stroke = 2f

        // In LTR, the start edge (outer edge of rail) is at x = 0 (stroke center = stroke / 2)
        val ltrX = railEdgeX(isRtl = false, totalWidth = width, strokeWidth = stroke, edge = RailEdge.START)
        assertEquals(1f, ltrX, 0.0001f)
        assertEquals(stroke / 2f, ltrX, 0.0001f)

        // In RTL, the start edge is at x = width (stroke center = width - stroke / 2)
        val rtlX = railEdgeX(isRtl = true, totalWidth = width, strokeWidth = stroke, edge = RailEdge.START)
        assertEquals(79f, rtlX, 0.0001f)
        assertEquals(width - stroke / 2f, rtlX, 0.0001f)
    }

    @Test
    fun railEdgeXEndEdgeCoordinates() {
        val width = 80f
        val stroke = 1f

        // In LTR, the end edge (inner divider facing app content) is at x = width
        val ltrX = railEdgeX(isRtl = false, totalWidth = width, strokeWidth = stroke, edge = RailEdge.END)
        assertEquals(79.5f, ltrX, 0.0001f)
        assertEquals(width - stroke / 2f, ltrX, 0.0001f)

        // In RTL, the end edge is at x = 0 (stroke center = stroke / 2)
        val rtlX = railEdgeX(isRtl = true, totalWidth = width, strokeWidth = stroke, edge = RailEdge.END)
        assertEquals(0.5f, rtlX, 0.0001f)
        assertEquals(stroke / 2f, rtlX, 0.0001f)
    }

    @Test
    fun railEdgeXDefaultEdgeIsEnd() {
        val width = 120f
        val stroke = 4f
        val defaultLtrX = railEdgeX(isRtl = false, totalWidth = width, strokeWidth = stroke)
        val explicitEndLtrX = railEdgeX(isRtl = false, totalWidth = width, strokeWidth = stroke, edge = RailEdge.END)
        assertEquals(explicitEndLtrX, defaultLtrX, 0.0001f)
        assertEquals(118f, defaultLtrX, 0.0001f)

        val defaultRtlX = railEdgeX(isRtl = true, totalWidth = width, strokeWidth = stroke)
        val explicitEndRtlX = railEdgeX(isRtl = true, totalWidth = width, strokeWidth = stroke, edge = RailEdge.END)
        assertEquals(explicitEndRtlX, defaultRtlX, 0.0001f)
        assertEquals(2f, defaultRtlX, 0.0001f)
    }

    @Test
    fun railEdgeXLtrOutputIsIdenticalToExistingFormula() {
        for (w in listOf(60f, 80f, 100f, 240f)) {
            for (s in listOf(1f, 1.5f, 2f, 3f)) {
                // Divider formula was size.width - strokePx / 2f
                val dividerOriginal = w - s / 2f
                val dividerNew = railEdgeX(isRtl = false, totalWidth = w, strokeWidth = s, edge = RailEdge.END)
                assertEquals(dividerOriginal, dividerNew, 0.00001f)

                // Accent bar formula was strokePx / 2f
                val accentOriginal = s / 2f
                val accentNew = railEdgeX(isRtl = false, totalWidth = w, strokeWidth = s, edge = RailEdge.START)
                assertEquals(accentOriginal, accentNew, 0.00001f)
            }
        }
    }
}
