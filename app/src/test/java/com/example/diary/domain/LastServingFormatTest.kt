package com.example.diary.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LastServingFormatTest {

    private val lastFormat = "Last: %1\$s"
    private val multiplierFormat = "%1\$s \u00d7 %2\$s"
    private val standardFormat = "%1\$s %2\$s"

    private fun oneServingText(quantity: Double): String {
        val count = pluralQuantityForServing(quantity)
        val formattedQty = formatServingQuantity(quantity)
        return if (count == 1) "$formattedQty serving" else "$formattedQty servings"
    }

    @Test
    fun oneServingReturnsSingular() {
        val result = formatLastServing(
            quantity = 1.0,
            label = "1 serving",
            lastValueFormat = lastFormat,
            multiplierNoGramsFormat = multiplierFormat,
            standardNoGramsFormat = standardFormat,
            oneServingFormatted = oneServingText(1.0)
        )
        assertEquals("Last: 1 serving", result)
    }

    @Test
    fun twoServingsReturnsPlural() {
        val result = formatLastServing(
            quantity = 2.0,
            label = "1 serving",
            lastValueFormat = lastFormat,
            multiplierNoGramsFormat = multiplierFormat,
            standardNoGramsFormat = standardFormat,
            oneServingFormatted = oneServingText(2.0)
        )
        assertEquals("Last: 2 servings", result)
    }

    @Test
    fun gramsRowUnchanged() {
        val result = formatLastServing(
            quantity = 200.0,
            label = "g",
            lastValueFormat = lastFormat,
            multiplierNoGramsFormat = multiplierFormat,
            standardNoGramsFormat = standardFormat,
            oneServingFormatted = oneServingText(200.0)
        )
        assertEquals("Last: 200 g", result)
    }

    @Test
    fun fractionalAndDigitPrefixedLabels() {
        val cupHalf = formatLastServing(
            quantity = 0.5,
            label = "cup",
            lastValueFormat = lastFormat,
            multiplierNoGramsFormat = multiplierFormat,
            standardNoGramsFormat = standardFormat,
            oneServingFormatted = oneServingText(0.5)
        )
        assertEquals("Last: 0.5 cup", cupHalf)

        val tabletTwo = formatLastServing(
            quantity = 2.0,
            label = "1 tablet",
            lastValueFormat = lastFormat,
            multiplierNoGramsFormat = multiplierFormat,
            standardNoGramsFormat = standardFormat,
            oneServingFormatted = oneServingText(2.0)
        )
        assertEquals("Last: 2 \u00d7 1 tablet", tabletTwo)
    }
}
