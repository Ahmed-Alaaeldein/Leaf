package com.example.ui.glass

import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [buildBackdropRenderEffect] fallback and API gating.
 * Note: AGSL shader compilation cannot run under Robolectric; first compile happens on device.
 */
class GlassRefractTest {

    private fun fakeBlur(radius: Float): RenderEffect =
        BlurEffect(radiusX = radius, radiusY = radius, edgeTreatment = TileMode.Clamp)

    @Test
    fun shaderThrowFallsBackToBlurAndReports() {
        val blurSentinel = fakeBlur(20f)
        val boom = RuntimeException("shader compile failed")
        var reported: Throwable? = null
        var blurCalls = 0

        val result = buildBackdropRenderEffect(
            tier = GlassTier.REFRACT,
            sdkInt = 33,
            blurRadiusPx = 20f,
            createRefract = { throw boom },
            createBlur = {
                blurCalls++
                blurSentinel
            },
            onRefractFailure = { reported = it },
            onBlurFailure = { error("Unexpected blur failure: $it") }
        )

        assertSame(boom, reported)
        assertEquals(1, blurCalls)
        assertSame(blurSentinel, result)
    }

    @Test
    fun api32SkipsRefractAndReturnsBlur() {
        val blurSentinel = fakeBlur(20f)
        var refractCalled = false

        val result = buildBackdropRenderEffect(
            tier = GlassTier.REFRACT,
            sdkInt = 32,
            blurRadiusPx = 20f,
            createRefract = {
                refractCalled = true
                fakeBlur(6f)
            },
            createBlur = { blurSentinel },
            onRefractFailure = { error("Unexpected refract failure: $it") },
            onBlurFailure = { error("Unexpected blur failure: $it") }
        )

        assertEquals(false, refractCalled)
        assertSame(blurSentinel, result)
    }

    @Test
    fun api30ReturnsNullEffect() {
        var refractCalled = false
        var blurCalled = false

        val result = buildBackdropRenderEffect(
            tier = GlassTier.REFRACT,
            sdkInt = 30,
            blurRadiusPx = 20f,
            createRefract = {
                refractCalled = true
                fakeBlur(6f)
            },
            createBlur = {
                blurCalled = true
                fakeBlur(20f)
            },
            onRefractFailure = { error("Unexpected refract failure: $it") },
            onBlurFailure = { error("Unexpected blur failure: $it") }
        )

        assertEquals(false, refractCalled)
        assertEquals(false, blurCalled)
        assertNull(result)
    }

    @Test
    fun refractSuccessReturnsRefractEffect() {
        val refractSentinel = fakeBlur(6f)
        var blurCalled = false

        val result = buildBackdropRenderEffect(
            tier = GlassTier.REFRACT,
            sdkInt = 33,
            blurRadiusPx = 20f,
            createRefract = { refractSentinel },
            createBlur = {
                blurCalled = true
                fakeBlur(20f)
            },
            onRefractFailure = { error("Unexpected refract failure: $it") },
            onBlurFailure = { error("Unexpected blur failure: $it") }
        )

        assertEquals(false, blurCalled)
        assertSame(refractSentinel, result)
        assertTrue(LIQUID_GLASS_REFRACT_AGSL.contains("content.eval("))
    }
}
