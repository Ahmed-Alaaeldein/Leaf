package com.example.bodymeasurements

import com.example.backup.data.BackupRestoreEngine
import com.example.backup.domain.BackupPrefClassification
import com.example.backup.domain.BackupPreferenceRegistry
import com.example.backup.domain.PrefStore
import com.example.backup.domain.PrefValueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure-JVM tests proving:
 * 1) `weight_entries` schema definition in UserDatabase 6.json is byte-identical to 5.json.
 * 2) `body_measurements` schema table & indices exist in 6.json and v6 identityHash is registered.
 * 3) All new Phase 25 AppSettings keys are classified in BackupPreferenceRegistry.
 */
class BodyMeasurementSchemaAndBackupTest {

    @Test
    fun `weight_entries table definition in schema v6 is identical to schema v5`() {
        val root = resolveProjectRoot()
        val v5File = File(root, "app/schemas/com.example.diary.data.UserDatabase/5.json")
        val v6File = File(root, "app/schemas/com.example.diary.data.UserDatabase/6.json")
        assertTrue("Missing 5.json", v5File.isFile)
        assertTrue("Missing 6.json", v6File.isFile)

        val v5Text = v5File.readText(Charsets.UTF_8)
        val v6Text = v6File.readText(Charsets.UTF_8)

        val v5WeightEntityBlock = extractEntityObjectBlock(v5Text, "weight_entries")
        val v6WeightEntityBlock = extractEntityObjectBlock(v6Text, "weight_entries")

        assertNotNull("weight_entries missing from 5.json", v5WeightEntityBlock)
        assertNotNull("weight_entries missing from 6.json", v6WeightEntityBlock)
        assertEquals(v5WeightEntityBlock, v6WeightEntityBlock)
    }

    @Test
    fun `schema v6 defines body_measurements table and indices and hash is registered`() {
        val root = resolveProjectRoot()
        val v6File = File(root, "app/schemas/com.example.diary.data.UserDatabase/6.json")
        val v6Text = v6File.readText(Charsets.UTF_8)

        val identityHash = Regex(""""identityHash"\s*:\s*"([a-f0-9]+)"""").find(v6Text)?.groupValues?.get(1)
        assertNotNull("v6 identityHash missing", identityHash)
        assertEquals(identityHash, BackupRestoreEngine.KNOWN_USER_DB_SCHEMA_HASHES[6])

        val bodyBlock = extractEntityObjectBlock(v6Text, "body_measurements")
        assertNotNull("body_measurements entity missing from 6.json", bodyBlock)
        bodyBlock!!
        for (expectedColumn in listOf(
            "metric_type",
            "value_canonical",
            "unit_code",
            "measured_at_ms",
            "epoch_day",
            "source_type",
            "source_package",
            "source_label",
            "hc_record_id",
            "import_status",
            "is_unusual",
            "note",
            "created_at"
        )) {
            assertTrue("Missing column '$expectedColumn' in 6.json", bodyBlock.contains(""""columnName": "$expectedColumn""""))
        }
        assertTrue(bodyBlock.contains("index_body_measurements_metric_type_epoch_day"))
        assertTrue(bodyBlock.contains("index_body_measurements_import_status_measured_at_ms"))
        assertTrue(bodyBlock.contains("index_body_measurements_metric_type_hc_record_id"))
        assertTrue(bodyBlock.contains("CREATE UNIQUE INDEX IF NOT EXISTS `index_body_measurements_metric_type_hc_record_id`"))
    }

    @Test
    fun `phase 25 settings keys are properly classified in BackupPreferenceRegistry`() {
        val hcEnabled = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "body_measurements_hc_enabled")
        assertTrue(hcEnabled is BackupPrefClassification.Included)
        assertEquals(PrefValueType.BOOLEAN, (hcEnabled as BackupPrefClassification.Included).valueType)

        val circUnit = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "circumference_unit")
        assertTrue(circUnit is BackupPrefClassification.Included)
        assertEquals(PrefValueType.STRING, (circUnit as BackupPrefClassification.Included).valueType)

        val lastSync = BackupPreferenceRegistry.classify(PrefStore.APP_SETTINGS, "body_measurements_last_sync_ms")
        assertTrue(lastSync is BackupPrefClassification.Excluded)
        assertFalse((lastSync as BackupPrefClassification.Excluded).reason.isBlank())
    }

    private fun extractEntityObjectBlock(schemaJson: String, tableName: String): String? {
        val marker = """"tableName": "$tableName""""
        val markerIdx = schemaJson.indexOf(marker)
        if (markerIdx < 0) return null

        // Walk backward to the opening '{' of this entity JSON object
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
