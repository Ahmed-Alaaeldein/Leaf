package com.example.ui.glass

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

/**
 * Draws a blurred, vertically mirrored copy of the NavHost's bottom strip into a BAR-SIZED
 * graphics layer (Rule C2). Placed behind the bar's tint and rim so icons/labels remain crisp.
 */
fun Modifier.glassBackdropEffect(state: GlassBackdropState): Modifier =
    this
        .onGloballyPositioned { coords -> state.updateBarBounds(coords) }
        .graphicsLayer {
            clip = true
            renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !state.isDisabled) {
                val radiusPx = LiquidGlassBlurRadius.toPx()
                if (radiusPx > 0f) {
                    try {
                        createBlurRenderEffect(radiusPx)
                    } catch (t: Throwable) {
                        state.reportFailure("BlurEffect creation failed", t)
                        null
                    }
                } else {
                    null
                }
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
