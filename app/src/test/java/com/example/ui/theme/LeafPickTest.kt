package com.example.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeafPickTest {

    @Test
    fun classicReturnsClassicValueWithoutEvaluatingEditorial() {
        var evaluated = false
        val picked = resolveLeafPick(isEditorial = false, classic = 42) {
            evaluated = true
            99
        }
        assertEquals(42, picked)
        assertFalse(evaluated)
    }

    @Test
    fun editorialEvaluatesAndReturnsEditorialValue() {
        var evaluated = false
        val picked = resolveLeafPick(isEditorial = true, classic = 42) {
            evaluated = true
            99
        }
        assertEquals(99, picked)
        assertTrue(evaluated)
    }
}
