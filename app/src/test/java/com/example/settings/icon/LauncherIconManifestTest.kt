package com.example.settings.icon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LauncherIconManifestTest {

    private val namespace = "com.example"
    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun locateMergedManifest(): File {
        val candidates = listOf(
            File("build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"),
            File("app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml")
        )
        return candidates.firstOrNull { it.isFile }
            ?: error(
                "Merged debug AndroidManifest.xml is missing. Expected at one of: " +
                    candidates.joinToString { it.absolutePath }
            )
    }

    private fun androidAttr(element: Element, attr: String): String =
        element.getAttributeNS(androidNs, attr).ifEmpty { element.getAttribute("android:$attr") }

    private fun normalizeComponentName(raw: String): String =
        if (raw.startsWith(".")) "$namespace$raw" else raw

    private fun hasMainAndLauncherFilter(componentElement: Element): Boolean {
        val filters = componentElement.getElementsByTagName("intent-filter")
        for (i in 0 until filters.length) {
            val filter = filters.item(i) as Element
            var hasMain = false
            var hasLauncher = false
            val actions = filter.getElementsByTagName("action")
            for (j in 0 until actions.length) {
                if (androidAttr(actions.item(j) as Element, "name") == "android.intent.action.MAIN") {
                    hasMain = true
                }
            }
            val categories = filter.getElementsByTagName("category")
            for (j in 0 until categories.length) {
                if (androidAttr(categories.item(j) as Element, "name") == "android.intent.category.LAUNCHER") {
                    hasLauncher = true
                }
            }
            if (hasMain && hasLauncher) return true
        }
        return false
    }

    @Test
    fun aliasesAndLauncherIntentFilterMatchOptions() {
        val manifestFile = locateMergedManifest()
        val document = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(manifestFile)
        document.documentElement.normalize()

        val activities = document.getElementsByTagName("activity")
        var mainActivity: Element? = null
        for (i in 0 until activities.length) {
            val el = activities.item(i) as Element
            if (normalizeComponentName(androidAttr(el, "name")) == "$namespace.MainActivity") {
                mainActivity = el
                break
            }
        }
        assertTrue("MainActivity must exist in merged manifest", mainActivity != null)
        assertFalse(
            "MainActivity must not declare MAIN + LAUNCHER intent-filter",
            hasMainAndLauncherFilter(mainActivity!!)
        )

        val aliasElements = document.getElementsByTagName("activity-alias")
        val aliasesByName = mutableMapOf<String, Element>()
        for (i in 0 until aliasElements.length) {
            val el = aliasElements.item(i) as Element
            val normalizedName = normalizeComponentName(androidAttr(el, "name"))
            aliasesByName[normalizedName] = el
        }

        val launcherAliasNames = aliasesByName
            .filterValues { hasMainAndLauncherFilter(it) }
            .keys
        assertEquals(
            "Merged manifest launcher alias set must match LAUNCHER_ICON_OPTIONS",
            LAUNCHER_ICON_OPTIONS.map { it.aliasClassName }.toSet(),
            launcherAliasNames
        )
        for (option in LAUNCHER_ICON_OPTIONS) {
            val alias = aliasesByName[option.aliasClassName]
            assertTrue("Option alias ${option.aliasClassName} must exist in merged manifest", alias != null)
            assertEquals(
                "Alias ${option.aliasClassName} must target MainActivity",
                "$namespace.MainActivity",
                normalizeComponentName(androidAttr(alias!!, "targetActivity"))
            )
            assertTrue(
                "Alias ${option.aliasClassName} must declare MAIN + LAUNCHER intent-filter",
                hasMainAndLauncherFilter(alias)
            )
        }
        val healthConnectAlias = aliasesByName["$namespace.ViewPermissionUsageActivity"]
            ?: aliasesByName["ViewPermissionUsageActivity"]
        assertTrue(
            "ViewPermissionUsageActivity alias must exist in merged manifest",
            healthConnectAlias != null
        )
        assertFalse(
            "ViewPermissionUsageActivity must not declare MAIN + LAUNCHER intent-filter",
            hasMainAndLauncherFilter(healthConnectAlias!!)
        )
    }

    @Test
    fun eachAliasIsExportedWithSingleDefaultEnabled() {
        val manifestFile = locateMergedManifest()
        val document = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }.newDocumentBuilder().parse(manifestFile)
        document.documentElement.normalize()

        val aliasElements = document.getElementsByTagName("activity-alias")
        val aliasesByName = mutableMapOf<String, Element>()
        for (i in 0 until aliasElements.length) {
            val el = aliasElements.item(i) as Element
            aliasesByName[normalizeComponentName(androidAttr(el, "name"))] = el
        }

        val expectedDefault = LAUNCHER_ICON_OPTIONS.single { it.isDefault }
        for (option in LAUNCHER_ICON_OPTIONS) {
            val alias = aliasesByName[option.aliasClassName]
            assertTrue("Option alias ${option.aliasClassName} must exist in merged manifest", alias != null)
            assertEquals(
                "Alias ${option.aliasClassName} must be exported",
                "true",
                androidAttr(alias!!, "exported")
            )
            if (option.id != expectedDefault.id) {
                assertEquals(
                    "Non-default alias ${option.aliasClassName} must be disabled",
                    "false",
                    androidAttr(alias, "enabled")
                )
            }
        }
        val enabledLauncherAliases = aliasesByName
            .filterValues { hasMainAndLauncherFilter(it) && androidAttr(it, "enabled") == "true" }
            .keys
        assertEquals(setOf(expectedDefault.aliasClassName), enabledLauncherAliases)
    }
}
