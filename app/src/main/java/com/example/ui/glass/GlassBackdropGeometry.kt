package com.example.ui.glass

/**
 * Pure affine mapping parameters to mirror the bottom strip of the NavHost source layer
 * vertically into the bar-sized glass backdrop layer:
 *
 * When applied with `translate(translateX, translateY)` followed by
 * `scale(scaleX = 1f, scaleY = -1f, pivot = Offset.Zero)`:
 * - bar-local `x` maps to source `x = barX - translateX = barX + (barLeftRootPx - srcLeftRootPx)`
 * - bar-local `y` maps to source `y = translateY - barY = srcHeightPx - max(0, gapPx) - barY`
 *
 * Drawing should be clipped vertically to `[0f, usableStripHeightPx]`.
 */
data class GlassBackdropMapping(
    val translateX: Float,
    val translateY: Float,
    val scaleY: Float = -1f,
    val usableStripHeightPx: Float
) {
    fun barToSourceX(barX: Float): Float = barX - translateX

    fun barToSourceY(barY: Float, srcHeightPx: Float): Float =
        (translateY - barY).coerceIn(0f, srcHeightPx)
}

/**
 * Computes the vertical-mirror transform from bar-local coordinates into NavHost source-layer
 * coordinates. Returns `null` when source/bar dimensions are non-positive, non-finite, or when
 * the gap covers the entire source layer leaving no pixels to mirror.
 */
fun computeGlassBackdropMapping(
    srcHeightPx: Float,
    gapPx: Float,
    barHeightPx: Float,
    srcLeftRootPx: Float,
    barLeftRootPx: Float
): GlassBackdropMapping? {
    if (!srcHeightPx.isFinite() || !gapPx.isFinite() || !barHeightPx.isFinite() ||
        !srcLeftRootPx.isFinite() || !barLeftRootPx.isFinite()
    ) {
        return null
    }
    if (srcHeightPx <= 0f || barHeightPx <= 0f) {
        return null
    }
    val effectiveGapPx = gapPx.coerceAtLeast(0f)
    val availableSrcPx = srcHeightPx - effectiveGapPx
    if (availableSrcPx <= 0f) {
        return null
    }
    val usableStripHeightPx = minOf(barHeightPx, availableSrcPx)
    return GlassBackdropMapping(
        translateX = srcLeftRootPx - barLeftRootPx,
        translateY = availableSrcPx,
        scaleY = -1f,
        usableStripHeightPx = usableStripHeightPx
    )
}
