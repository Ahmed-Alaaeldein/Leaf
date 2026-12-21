package com.example.ui.glass

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.util.concurrent.atomic.AtomicBoolean

private const val LOG_TAG = "GlassBackdrop"

const val TAG_GLASS_SOURCE_WRAPPER = "glass_source_wrapper"
const val TAG_GLASS_BACKDROP_LAYER = "glass_backdrop_layer"

val LiquidGlassBlurRadius = 20.dp

/**
 * Tunable REFRACT tier constants. Adjust individual values in one line.
 */
object LiquidGlassRefractTokens {
    val REFRACT_BLUR_RADIUS = 6.dp
    val REFRACT_EDGE_BAND_DP = 14.dp
    val REFRACT_STRENGTH_DP = 10.dp
    const val REFRACT_TINT_ALPHA_DELTA = 0.12f
    // Raised from 0.66f: Classic Dark unselected (#9CA3AF on #171A21) over pure white falls
    // below WCAG 4.5:1 below ~0.862f (0.66f..0.86f fail; 0.87f achieves 4.64:1).
    const val REFRACT_TINT_ALPHA_FLOOR = 0.87f
}

/**
 * Single-pass, single-tap AGSL lens-style edge refraction shader (API 33+).
 * No animation, no chromatic aberration, no per-frame uniform updates.
 * Shifts pixels near the bar edges inward toward the bar center with a quadratic falloff;
 * guards both zero bandPx and zero-length direction vector to prevent NaNs.
 */
internal const val LIQUID_GLASS_REFRACT_AGSL = """
uniform shader content;
uniform float2 size;
uniform float bandPx;
uniform float strengthPx;

half4 main(float2 c) {
    float d = min(min(c.x, size.x - c.x), min(c.y, size.y - c.y));
    float t = bandPx > 0.0 ? clamp(1.0 - d / bandPx, 0.0, 1.0) : 0.0;
    float displacement = t * t * strengthPx;
    float2 toCenter = size * 0.5 - c;
    float len = length(toCenter);
    float2 dir = len > 0.0001 ? (toCenter / len) : float2(0.0, 0.0);
    return content.eval(c + dir * displacement);
}
"""

private class RefractEffectCache {
    private var shader: RuntimeShader? = null
    private var lastWidth: Float = -1f
    private var lastHeight: Float = -1f
    private var lastBandPx: Float = -1f
    private var lastStrengthPx: Float = -1f
    private var lastBlurPx: Float = -1f
    private var cachedEffect: RenderEffect? = null

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun getOrCreate(
        width: Float,
        height: Float,
        bandPx: Float,
        strengthPx: Float,
        blurPx: Float
    ): RenderEffect? {
        if (width <= 0f || height <= 0f) return null
        val existing = cachedEffect
        if (existing != null &&
            lastWidth == width &&
            lastHeight == height &&
            lastBandPx == bandPx &&
            lastStrengthPx == strengthPx &&
            lastBlurPx == blurPx
        ) {
            return existing
        }
        val runtimeShader = shader ?: RuntimeShader(LIQUID_GLASS_REFRACT_AGSL).also { shader = it }
        runtimeShader.setFloatUniform("size", width, height)
        runtimeShader.setFloatUniform("bandPx", bandPx)
        runtimeShader.setFloatUniform("strengthPx", strengthPx)
        val shaderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(runtimeShader, "content")
        // createChainEffect(outer, inner) applies inner (shader) FIRST on the sharp backdrop,
        // then applies outer (light blur) to soften the refracted result.
        val composed = if (blurPx > 0f) {
            val blurEffect = android.graphics.RenderEffect.createBlurEffect(
                blurPx,
                blurPx,
                android.graphics.Shader.TileMode.CLAMP
            )
            android.graphics.RenderEffect.createChainEffect(blurEffect, shaderEffect).asComposeRenderEffect()
        } else {
            shaderEffect.asComposeRenderEffect()
        }
        lastWidth = width
        lastHeight = height
        lastBandPx = bandPx
        lastStrengthPx = strengthPx
        lastBlurPx = blurPx
        cachedEffect = composed
        return composed
    }
}

private val hasLoggedFailure = AtomicBoolean(false)

@Volatile
private var sessionBackdropDisabled: Boolean = false

fun isGlassBackdropDisabledForSession(): Boolean = sessionBackdropDisabled

private fun recordBackdropFailureOnce(reason: String, error: Throwable) {
    if (error is VirtualMachineError) throw error
    sessionBackdropDisabled = true
    if (hasLoggedFailure.compareAndSet(false, true)) {
        Log.w(LOG_TAG, "Liquid glass backdrop disabled for session ($reason); falling back to STATIC", error)
    }
}

/**
 * Holds the recorded NavHost source [GraphicsLayer] and layout rects needed by the bar-sized
 * blurred backdrop effect.
 *
 * Rule C2: [layer] records the full NavHost content ONCE with NO RenderEffect. Only the
 * bar-sized effect modifier ([glassBackdropEffect]) carries a [BlurEffect].
 */
class GlassBackdropState(
    val layer: GraphicsLayer
) {
    private var srcMeasured by mutableStateOf(false)
    private var srcLeftRootPx by mutableFloatStateOf(0f)
    private var srcBottomRootPx by mutableFloatStateOf(0f)
    private var srcHeightPx by mutableFloatStateOf(0f)

    private var barMeasured by mutableStateOf(false)
    private var barLeftRootPx by mutableFloatStateOf(0f)
    private var barTopRootPx by mutableFloatStateOf(0f)
    private var barHeightPx by mutableFloatStateOf(0f)

    val isDisabled: Boolean
        get() = sessionBackdropDisabled

    fun updateSourceBounds(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        val topLeft = coordinates.positionInRoot()
        val height = coordinates.size.height.toFloat()
        val bottom = topLeft.y + height
        if (srcLeftRootPx != topLeft.x) srcLeftRootPx = topLeft.x
        if (srcBottomRootPx != bottom) srcBottomRootPx = bottom
        if (srcHeightPx != height) srcHeightPx = height
        if (!srcMeasured) srcMeasured = true
    }

    fun updateBarBounds(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        val topLeft = coordinates.positionInRoot()
        val height = coordinates.size.height.toFloat()
        if (barLeftRootPx != topLeft.x) barLeftRootPx = topLeft.x
        if (barTopRootPx != topLeft.y) barTopRootPx = topLeft.y
        if (barHeightPx != height) barHeightPx = height
        if (!barMeasured) barMeasured = true
    }

    fun computeMapping(): GlassBackdropMapping? {
        if (!srcMeasured || !barMeasured || isDisabled) return null
        return computeGlassBackdropMapping(
            srcHeightPx = srcHeightPx,
            gapPx = barTopRootPx - srcBottomRootPx,
            barHeightPx = barHeightPx,
            srcLeftRootPx = srcLeftRootPx,
            barLeftRootPx = barLeftRootPx
        )
    }

    private val refractCache = RefractEffectCache()

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    internal fun getOrCreateRefractEffect(
        width: Float,
        height: Float,
        bandPx: Float,
        strengthPx: Float,
        blurPx: Float
    ): RenderEffect? = refractCache.getOrCreate(width, height, bandPx, strengthPx, blurPx)

    fun reportFailure(reason: String, error: Throwable) {
        recordBackdropFailureOnce(reason, error)
    }
}

@Composable
fun rememberGlassBackdropState(): GlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdropState(layer) }
}

/**
 * Records the NavHost content once into [state.layer] without applying any RenderEffect (Rule C2).
 * Attach ONLY when [GlassTier] is BLUR or REFRACT and the bottom bar is shown.
 */
fun Modifier.glassSource(state: GlassBackdropState): Modifier =
    this
        .onGloballyPositioned { coords -> state.updateSourceBounds(coords) }
        .drawWithContent {
            if (state.isDisabled) {
                drawContent()
                return@drawWithContent
            }
            try {
                state.layer.record {
                    this@drawWithContent.drawContent()
                }
                drawLayer(state.layer)
            } catch (t: Throwable) {
                state.reportFailure("source layer record/draw failed", t)
                drawContent()
            }
        }
        .testTag(TAG_GLASS_SOURCE_WRAPPER)

@RequiresApi(Build.VERSION_CODES.S)
private fun createBlurRenderEffect(radiusPx: Float): RenderEffect =
    BlurEffect(
        radiusX = radiusPx,
        radiusY = radiusPx,
        edgeTreatment = TileMode.Clamp
    )

internal fun buildBackdropRenderEffect(
    tier: GlassTier,
    sdkInt: Int,
    blurRadiusPx: Float,
    createRefract: () -> RenderEffect?,
    createBlur: (Float) -> RenderEffect,
    onRefractFailure: (Throwable) -> Unit,
    onBlurFailure: (Throwable) -> Unit
): RenderEffect? {
    if (tier == GlassTier.REFRACT && sdkInt >= Build.VERSION_CODES.TIRAMISU) {
        try {
            val refract = createRefract()
            if (refract != null) return refract
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            onRefractFailure(t)
        }
    }
    return if (sdkInt >= Build.VERSION_CODES.S && blurRadiusPx > 0f) {
        try {
            createBlur(blurRadiusPx)
        } catch (t: Throwable) {
            if (t is VirtualMachineError) throw t
            onBlurFailure(t)
            null
        }
    } else {
        null
    }
}

/**
 * Draws a blurred (or, for REFRACT on API 33+, edge-refracted then lightly blurred),
 * vertically mirrored copy of the NavHost's bottom strip into a BAR-SIZED graphics layer
 * (Rule C2). Placed behind the bar's tint and rim so icons/labels remain crisp.
 */
fun Modifier.glassBackdropEffect(
    state: GlassBackdropState,
    glassTier: GlassTier = GlassTier.BLUR
): Modifier =
    this
        .onGloballyPositioned { coords -> state.updateBarBounds(coords) }
        .graphicsLayer {
            clip = true
            renderEffect = if (!state.isDisabled) {
                val blurRadiusPx = LiquidGlassBlurRadius.toPx()
                buildBackdropRenderEffect(
                    tier = glassTier,
                    sdkInt = Build.VERSION.SDK_INT,
                    blurRadiusPx = blurRadiusPx,
                    createRefract = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            state.getOrCreateRefractEffect(
                                width = size.width,
                                height = size.height,
                                bandPx = LiquidGlassRefractTokens.REFRACT_EDGE_BAND_DP.toPx(),
                                strengthPx = LiquidGlassRefractTokens.REFRACT_STRENGTH_DP.toPx(),
                                blurPx = LiquidGlassRefractTokens.REFRACT_BLUR_RADIUS.toPx()
                            )
                        } else {
                            null
                        }
                    },
                    createBlur = { radiusPx ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            createBlurRenderEffect(radiusPx)
                        } else {
                            throw IllegalStateException("BlurEffect requires API 31+")
                        }
                    },
                    onRefractFailure = { t -> state.reportFailure("REFRACT shader failed", t) },
                    onBlurFailure = { t -> state.reportFailure("BlurEffect creation failed", t) }
                )
            } else {
                null
            }
        }
        .drawBehind {
            if (state.isDisabled) return@drawBehind
            val mapping = state.computeMapping() ?: return@drawBehind
            val clipBottom = mapping.usableStripHeightPx.coerceIn(0f, size.height)
            if (clipBottom <= 0f) return@drawBehind
            try {
                clipRect(left = 0f, top = 0f, right = size.width, bottom = clipBottom) {
                    withTransform({
                        translate(left = mapping.translateX, top = mapping.translateY)
                        scale(scaleX = 1f, scaleY = mapping.scaleY, pivot = Offset.Zero)
                    }) {
                        drawLayer(state.layer)
                    }
                }
            } catch (t: Throwable) {
                state.reportFailure("bar backdrop draw failed", t)
            }
        }
