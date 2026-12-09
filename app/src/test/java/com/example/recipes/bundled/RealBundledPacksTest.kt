package com.example.recipes.bundled

import com.example.recipes.bundled.domain.BundledPackManifest
import com.example.recipes.bundled.domain.BundledPackParseResult
import com.example.recipes.bundled.domain.BundledPackParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RealBundledPacksTest {

    private fun resolveRecipesDir(): File {
        val candidates = listOf(
            File("src/main/assets/recipes"),
            File("app/src/main/assets/recipes")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate recipes assets dir in $candidates (cwd=${File(".").absolutePath})")
    }

    private fun discoverPackDirs(): List<File> {
        val dirs = resolveRecipesDir()
            .listFiles { file -> file.isDirectory }
            ?.sortedBy { it.name }
            ?: emptyList()
        assertTrue("Expected at least one bundled recipe pack directory", dirs.isNotEmpty())
        return dirs
    }

    private fun parsePack(packDir: File): BundledPackParseResult {
        val recipesFile = File(packDir, "recipes.jsonl")
        assertTrue("Missing recipes.jsonl in ${packDir.name}", recipesFile.isFile)
        return BundledPackParser.parseRecipesJsonl(recipesFile.readText(Charsets.UTF_8))
    }

    private fun findFirstBadLineDetail(packDir: File): String {
        val lines = File(packDir, "recipes.jsonl").readLines(Charsets.UTF_8)
        val seen = HashSet<String>()
        lines.forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@forEachIndexed
            val parsed = BundledPackParser.parseRecipeLine(trimmed)
            val lineNo = idx + 1
            if (parsed == null) {
                return "pack=${packDir.name} line=$lineNo invalid raw=$trimmed"
            }
            if (!seen.add(parsed.key)) {
                return "pack=${packDir.name} line=$lineNo duplicateKey=${parsed.key}"
            }
        }
        return "pack=${packDir.name} unknown line defect"
    }

    @Test
    fun manifestsParseWithExpectedVersions() {
        val packDirs = discoverPackDirs()
        val manifests = LinkedHashMap<String, BundledPackManifest>()
        for (dir in packDirs) {
            val manifestFile = File(dir, "manifest.json")
            assertTrue("Missing manifest.json in ${dir.name}", manifestFile.isFile)
            val parsed = BundledPackParser.parseManifest(manifestFile.readText(Charsets.UTF_8))
            assertNotNull("Failed to parse manifest for ${dir.name}", parsed)
            assertEquals("manifest.packId mismatch for ${dir.name}", dir.name, parsed!!.packId)
            manifests[dir.name] = parsed
        }
        assertEquals("Expected egypt dataVersion == 3", 3, manifests["egypt"]?.dataVersion)
        assertEquals("Expected algeria dataVersion == 1", 1, manifests["algeria"]?.dataVersion)
    }

    @Test
    fun packsParseCleanlyWithExpectedCounts() {
        val packDirs = discoverPackDirs()
        val counts = LinkedHashMap<String, Int>()
        for (dir in packDirs) {
            val result = parsePack(dir)
            val detail = if (result.invalidLineCount > 0 || result.duplicateKeyCount > 0) {
                findFirstBadLineDetail(dir)
            } else {
                ""
            }
            assertEquals("Invalid lines in ${dir.name}: $detail", 0, result.invalidLineCount)
            assertEquals("Duplicate keys in ${dir.name}: $detail", 0, result.duplicateKeyCount)
            assertFalse("Pack ${dir.name} was truncated", result.truncated)
            counts[dir.name] = result.recipes.size
        }
        assertEquals("Expected 30 egypt recipes", 30, counts["egypt"])
        assertEquals("Expected 27 algeria recipes", 27, counts["algeria"])
    }

    @Test
    fun keysAreUniqueAndMatchPackPrefix() {
        val packDirs = discoverPackDirs()
        val seenKeys = LinkedHashMap<String, String>()
        for (dir in packDirs) {
            val result = parsePack(dir)
            result.recipes.forEachIndexed { idx, recipe ->
                val existingPack = seenKeys.put(recipe.key, dir.name)
                assertEquals(
                    "Duplicate key across packs at ${dir.name} line=${idx + 1}: ${recipe.key}",
                    null,
                    existingPack
                )
                when (dir.name) {
                    "egypt" -> assertTrue(
                        "Egypt key at line=${idx + 1} must start with eg_: ${recipe.key}",
                        recipe.key.startsWith("eg_")
                    )
                    "algeria" -> assertTrue(
                        "Algeria key at line=${idx + 1} must start with dz_: ${recipe.key}",
                        recipe.key.startsWith("dz_")
                    )
                }
            }
        }
    }

    @Test
    fun ingredientFoodIdsMatchUsdaPattern() {
        val usdaPattern = Regex("^USDA_(SR_LEGACY|FOUNDATION):[0-9]+$")
        for (dir in discoverPackDirs()) {
            val result = parsePack(dir)
            result.recipes.forEachIndexed { idx, recipe ->
                for (ingredient in recipe.ingredients) {
                    assertTrue(
                        "Invalid foodId in ${dir.name} line=${idx + 1} key=${recipe.key}: ${ingredient.foodId}",
                        usdaPattern.matches(ingredient.foodId)
                    )
                }
            }
        }
    }

    @Test
    fun recipesHaveUniqueFoodsAndValidServings() {
        for (dir in discoverPackDirs()) {
            val result = parsePack(dir)
            result.recipes.forEachIndexed { idx, recipe ->
                assertTrue(
                    "Servings out of 1..100 in ${dir.name} line=${idx + 1} key=${recipe.key}: ${recipe.servings}",
                    recipe.servings in 1..100
                )
                val foodIds = recipe.ingredients.map { it.foodId }
                assertEquals(
                    "Duplicate foodIds in ${dir.name} line=${idx + 1} key=${recipe.key}",
                    foodIds.size,
                    foodIds.toSet().size
                )
            }
        }
    }
}
