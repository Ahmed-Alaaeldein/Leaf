package com.example.hydration

import com.example.backup.data.BackupRestoreEngine
import com.example.backup.domain.BackupPrefClassification
import com.example.backup.domain.BackupPreferenceRegistry
import com.example.backup.domain.PrefStore
import com.example.backup.domain.PrefValueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure-JVM tests verifying:
 * 1) Every existing table in UserDatabase 7.json is byte-identical to 6.json.
 * 2) water_log schema & index exist in 7.json and v7 identityHash is registered.
 * 3) All 5 Phase 48A hydration AppSettings keys are classified as Included in BackupPreferenceRegistry.
 */
class HydrationSchemaAndBackupTest {

    @Test
    fun `all existing tables in schema v7 are identical to schema v6`() {
        val root = resolveProjectRoot()
        val v6File = File(root, "app/schemas/com.example.diary.data.UserDatabase/6.json")
        val v7File = File(root, "app/schemas/com.example.diary.data.UserDatabase/7.json")
        assertTrue("Missing 6.json", v6File.isFile)
        assertTrue("Missing 7.json", v7File.isFile)

        val v6Text = v6File.readText(Charsets.UTF_8)
        val v7Text = v7File.readText(Charsets.UTF_8)

        val existingTables = listOf(
            "diary_entries",
            "workout_sessions",
            "workout_exercises",
            "workout_sets",
            "routines",
            "routine_exercises",
            "weight_entries",
            "saved_meals",
            "saved_meal_items",
            "body_measurements"
        )
        for (table in existingTables) {
            val v6Block = extractEntityObjectBlock(v6Text, table)
            val v7Block = extractEntityObjectBlock(v7Text, table)
            assertNotNull("$table missing from 6.json", v6Block)
            assertNotNull("$table missing from 7.json", v7Block)
            assertEquals("Table $table changed between v6 and v7", v6Block, v7Block)
        }
    }

    @Test
    fun `schema v7 defines water_log table and index and hash is registered`() {
        val root = resolveProjectRoot()
        val v7File = File(root, "app/schemas/com.example.diary.data.UserDatabase/7.json")
        val v7Text = v7File.readText(Charsets.UTF_8)

        val identityHash = Regex(""""identityHash"\s*:\s*"([a-f0-9]+)"""").find(v7Text)?.groupValues?.get(1)
        assertNotNull("v7 identityHash missing", identityHash)
        assertEquals(identityHash, BackupRestoreEngine.KNOWN_USER_DB_SCHEMA_HASHES[7])

        val waterBlock = extractEntityObjectBlock(v7Text, "water_log")
        assertNotNull("water_log entity missing from 7.json", waterBlock)
        waterBlock!!
        for (expectedColumn in listOf("id", "date", "amount_ml", "logged_at", "label")) {
            assertTrue("Missing column '$expectedColumn' in 7.json", waterBlock.contains(""""columnName": "$expectedColumn""""))
        }
        assertTrue(waterBlock.contains("index_water_log_date_logged_at"))
        assertTrue(
            waterBlock.contains("CREATE INDEX IF NOT EXISTS `index_water_log_date_logged_at` ON `\${TABLE_NAME}` (`date`, `logged_at`)")
        )
    }

    @Test
    fun `phase 48A hydration settings keys are Included in BackupPreferenceRegistry`() {
        val expected = mapOf(
            "hydration_enabled" to PrefValueType.BOOLEAN,
            "hydration_target_mode" to PrefValueType.STRING,
            "hydration_custom_target_ml" to PrefValueType.INT,
            "hydration_training_extra_ml" to PrefValueType.INT,
            "hydration_volume_unit" to PrefValueType.STRING
        )
        for ((key, expectedType) in expected) {
            val entry = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, key)
            assertTrue("Expected $key to be Included, was $entry", entry is BackupPrefClassification.Included)
            assertEquals(expectedType, (entry as BackupPrefClassification.Included).valueType)
        }
    }

    private fun extractEntityObjectBlock(schemaJson: String, tableName: String): String? {
        val marker = """"tableName": "$tableName""""
        val markerIdx = schemaJson.indexOf(marker)
        if (markerIdx < 0) return null

        var openIdx = markerIdx
        while (openIdx >= 0 && schemaJson[openIdx] != '{') {
            openIdx--
        }
        if (openIdx < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIdx until schemaJson.length) {
            val ch = schemaJson[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (ch == '{') depth++
                else if (ch == '}') {
                    depth--
                    if (depth == 0) {
                        return schemaJson.substring(openIdx, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun resolveProjectRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".")
        while (cur != null) {
            if (File(cur, "app/schemas").isDirectory) return cur
            cur = cur.parentFile
        }
        return File(System.getProperty("user.dir") ?: ".")
    }
}
