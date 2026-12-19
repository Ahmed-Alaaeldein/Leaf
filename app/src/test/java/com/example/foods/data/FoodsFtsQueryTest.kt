package com.example.foods.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FoodsFtsQueryTest {

    @Test
    fun testSingleWordPrefixMatch() {
        // "chick" -> "\"chick*\"" (quotes around token + asterisk inside)
        val result = buildFtsMatchQuery("chick")
        assertEquals("\"chick*\"", result)
    }

    @Test
    fun testMultipleWordsImplicitAnd() {
        // "chicken breast" -> "\"chicken*\" \"breast*\"" (both tokens, implicit AND)
        val result = buildFtsMatchQuery("chicken breast")
        assertEquals("\"chicken*\" \"breast*\"", result)
    }

    @Test
    fun testDoubleQuotesStrippedFromUserTokens() {
        // User inputs with quotes: quotes removed first so they do not break FTS syntax
        val result1 = buildFtsMatchQuery("\"chick\"")
        assertEquals("\"chick*\"", result1)

        val result2 = buildFtsMatchQuery("\"chicken\" \"breast\"")
        assertEquals("\"chicken*\" \"breast*\"", result2)

        val result3 = buildFtsMatchQuery("chicken \"breast\"")
        assertEquals("\"chicken*\" \"breast*\"", result3)
    }

    @Test
    fun testHyphensColonsParenthesesDoNotThrow() {
        // Hyphens, colons, parentheses replaced safely with whitespace
        val resultHyphen = buildFtsMatchQuery("chicken-breast")
        assertEquals("\"chicken*\" \"breast*\"", resultHyphen)

        val resultColon = buildFtsMatchQuery("category: poultry")
        assertEquals("\"category*\" \"poultry*\"", resultColon)

        val resultParens = buildFtsMatchQuery("chicken (raw)")
        assertEquals("\"chicken*\" \"raw*\"", resultParens)

        val resultComplex = buildFtsMatchQuery("USDA_SR_LEGACY:171287 - (egg) \"fresh\"")
        assertEquals("\"USDA*\" \"SR*\" \"LEGACY*\" \"171287*\" \"egg*\" \"fresh*\"", resultComplex)
    }

    @Test
    fun testOnlySymbolsReturnsEmptyResult() {
        // Symbol-only queries must never throw and must return empty string
        val result1 = buildFtsMatchQuery("::: --- ((( ))) \"\"\"")
        assertEquals("", result1)

        val result2 = buildFtsMatchQuery("!@#$%^&*()_+-=[]{}|;':,.<>?/")
        assertEquals("", result2)

        val result3 = buildFtsMatchQuery("*** \"\"\" --- :::")
        assertEquals("", result3)
    }

    @Test
    fun testEmptyAndBlankQueryReturnsEmptyResult() {
        assertEquals("", buildFtsMatchQuery(""))
        assertEquals("", buildFtsMatchQuery("   "))
        assertEquals("", buildFtsMatchQuery("\t\n"))
    }

    @Test
    fun testFtsKeywordsOnlyReturnsEmptyResult() {
        // FTS operators when alone should not produce stray operator tokens
        assertEquals("", buildFtsMatchQuery("AND"))
        assertEquals("", buildFtsMatchQuery("OR NOT"))
        assertEquals("", buildFtsMatchQuery("and or not"))
    }

    @Test
    fun testPluralStemmingMatchesRequiredWordsAndGuards() {
        // "oes" -> drop "es"
        assertEquals("\"sweet*\" \"potato*\"", buildFtsMatchQuery("sweet potatoes"))
        assertEquals("\"tomato*\"", buildFtsMatchQuery("tomatoes"))

        // "ies" -> drop "ies" (prefix matches berry/berries)
        assertEquals("\"berr*\"", buildFtsMatchQuery("berries"))
        assertEquals("\"strawberr*\"", buildFtsMatchQuery("strawberries"))

        // "ses"/"xes"/"ches"/"shes" -> drop "es"
        assertEquals("\"gas*\"", buildFtsMatchQuery("gases"))
        assertEquals("\"box*\"", buildFtsMatchQuery("boxes"))
        assertEquals("\"peach*\"", buildFtsMatchQuery("peaches"))
        assertEquals("\"dish*\"", buildFtsMatchQuery("dishes"))

        // single trailing "s" -> drop "s"
        assertEquals("\"egg*\"", buildFtsMatchQuery("eggs"))
        assertEquals("\"oat*\"", buildFtsMatchQuery("oats"))
        assertEquals("\"almond*\"", buildFtsMatchQuery("almonds"))

        // unchanged words: "ss", "us", "is", non-plural, short token, and 3-letter stem guard
        assertEquals("\"glass*\"", buildFtsMatchQuery("glass"))
        assertEquals("\"hummus*\"", buildFtsMatchQuery("hummus"))
        assertEquals("\"rice*\"", buildFtsMatchQuery("rice"))
        assertEquals("\"pies*\"", buildFtsMatchQuery("pies"))
        assertEquals("\"iris*\"", buildFtsMatchQuery("iris"))
        assertEquals("\"bus*\"", buildFtsMatchQuery("bus"))

        // mixed case preserved while stemming
        assertEquals("\"Sweet*\" \"Potato*\"", buildFtsMatchQuery("Sweet Potatoes"))

        // numerics not stemmed, symbols stripped, operators filtered
        assertEquals("\"2024*\" \"100s*\" \"potato*\"", buildFtsMatchQuery("2024 AND 100s OR NOT (potatoes)!"))
    }
}
