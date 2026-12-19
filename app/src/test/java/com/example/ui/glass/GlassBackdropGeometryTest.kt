package com.example.ui.glass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GlassBackdropGeometryTest {

    @Test
    fun gapZeroMirrorsDirectlyAcrossNavHostBottomEdge() {
        val mapping = computeGlassBackdropMapping(
            srcHeightPx = 600f,
            gapPx = 0f,
            barHeightPx = 80f,
            srcLeftRootPx = 0f,
            barLeftRootPx = 0f
        )
        assertNotNull(mapping)
        mapping!!
        assertEquals(0f, mapping.translateX, 0.001f)
        assertEquals(600f, mapping.translateY, 0.001f)
        assertEquals(-1f, mapping.scaleY, 0.001f)
        assertEquals(80f, mapping.usableStripHeightPx, 0.001f)
        assertEquals(600f, mapping.barToSourceY(0f, 600f), 0.001f)
        assertEquals(560f, mapping.barToSourceY(40f, 600f), 0.001f)
        assertEquals(520f, mapping.barToSourceY(80f, 600f), 0.001f)
    }

    @Test
    fun gap16dpOffsetsMirrorStartAboveCrown() {
        // At density 3f, 16dp crown = 48px
        val mapping = computeGlassBackdropMapping(
            srcHeightPx = 1800f,
            gapPx = 48f,
            barHeightPx = 240f,
            srcLeftRootPx = 0f,
            barLeftRootPx = 24f
        )
        assertNotNull(mapping)
        mapping!!
        assertEquals(-24f, mapping.translateX, 0.001f)
        assertEquals(1752f, mapping.translateY, 0.001f)
        assertEquals(-1f, mapping.scaleY, 0.001f)
        assertEquals(240f, mapping.usableStripHeightPx, 0.001f)
        assertEquals(1752f, mapping.barToSourceY(0f, 1800f), 0.001f)
        assertEquals(1512f, mapping.barToSourceY(240f, 1800f), 0.001f)
        assertEquals(24f, mapping.barToSourceX(0f), 0.001f)
    }

    @Test
    fun barHeightGreaterThanSourceHeightClampsUsableStripAndSourceY() {
        val mapping = computeGlassBackdropMapping(
            srcHeightPx = 100f,
            gapPx = 16f,
            barHeightPx = 150f,
            srcLeftRootPx = 0f,
            barLeftRootPx = 0f
        )
        assertNotNull(mapping)
        mapping!!
        assertEquals(84f, mapping.usableStripHeightPx, 0.001f)
        assertEquals(84f, mapping.translateY, 0.001f)
        assertEquals(84f, mapping.barToSourceY(0f, 100f), 0.001f)
        assertEquals(0f, mapping.barToSourceY(84f, 100f), 0.001f)
        assertEquals(0f, mapping.barToSourceY(150f, 100f), 0.001f)
    }

    @Test
    fun negativeGapClampsToZero() {
        val mapping = computeGlassBackdropMapping(
            srcHeightPx = 500f,
            gapPx = -20f,
            barHeightPx = 80f,
            srcLeftRootPx = 0f,
            barLeftRootPx = 0f
        )
        assertNotNull(mapping)
        mapping!!
        assertEquals(500f, mapping.translateY, 0.001f)
        assertEquals(80f, mapping.usableStripHeightPx, 0.001f)
        assertEquals(500f, mapping.barToSourceY(0f, 500f), 0.001f)
    }

    @Test
    fun rtlAndHorizontalOffsetAlignsSourceXCorrectly() {
        // NavHost starts at x=80px (e.g., side rail in RTL/tablet), bar starts at x=88px (8px inset)
        val mapping = computeGlassBackdropMapping(
            srcHeightPx = 700f,
            gapPx = 16f,
            barHeightPx = 80f,
            srcLeftRootPx = 80f,
            barLeftRootPx = 88f
        )
        assertNotNull(mapping)
        mapping!!
        assertEquals(-8f, mapping.translateX, 0.001f)
        assertEquals(8f, mapping.barToSourceX(0f), 0.001f)
        assertEquals(108f, mapping.barToSourceX(100f), 0.001f)
    }

    @Test
    fun barShiftedLeftOfSourceUsesPositiveTranslateX() {
        val mapping = computeGlassBackdropMapping(
            srcHeightPx = 700f,
            gapPx = 0f,
            barHeightPx = 80f,
            srcLeftRootPx = 16f,
            barLeftRootPx = 4f
        )
        assertNotNull(mapping)
        mapping!!
        assertEquals(12f, mapping.translateX, 0.001f)
        assertEquals(88f, mapping.barToSourceX(100f), 0.001f)
    }

    @Test
    fun zeroSourceHeightReturnsNull() {
        assertNull(
            computeGlassBackdropMapping(
                srcHeightPx = 0f,
                gapPx = 0f,
                barHeightPx = 80f,
                srcLeftRootPx = 0f,
                barLeftRootPx = 0f
            )
        )
    }

    @Test
    fun zeroBarHeightReturnsNull() {
        assertNull(
            computeGlassBackdropMapping(
                srcHeightPx = 600f,
                gapPx = 16f,
                barHeightPx = 0f,
                srcLeftRootPx = 0f,
                barLeftRootPx = 0f
            )
        )
    }

    @Test
    fun gapCoveringOrExceedingSourceHeightReturnsNull() {
        assertNull(
            computeGlassBackdropMapping(
                srcHeightPx = 64f,
                gapPx = 64f,
                barHeightPx = 80f,
                srcLeftRootPx = 0f,
                barLeftRootPx = 0f
            )
        )
        assertNull(
            computeGlassBackdropMapping(
                srcHeightPx = 64f,
                gapPx = 100f,
                barHeightPx = 80f,
                srcLeftRootPx = 0f,
                barLeftRootPx = 0f
            )
        )
    }

    @Test
    fun nonFiniteInputsReturnNull() {
        assertNull(computeGlassBackdropMapping(Float.NaN, 0f, 80f, 0f, 0f))
        assertNull(computeGlassBackdropMapping(600f, Float.POSITIVE_INFINITY, 80f, 0f, 0f))
        assertNull(computeGlassBackdropMapping(600f, 0f, Float.NEGATIVE_INFINITY, 0f, 0f))
    }
}
