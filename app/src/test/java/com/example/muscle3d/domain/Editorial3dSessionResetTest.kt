package com.example.muscle3d.domain

import com.example.muscle3d.ui.Muscle3dEngineHolder
import com.example.muscle3d.ui.Muscle3dRenderMode
import com.example.muscle3d.ui.Muscle3dStylePalette
import com.example.muscle3d.ui.Muscle3dViewportState
import com.example.ui.theme.Editorial3dPaletteConstants
import com.example.ui.theme.buildEditorialMuscle3dStylePalette
import com.example.ui.theme.clampEditorialTemplateClayTone
import com.example.ui.theme.highlightedRoleArgbsForContrastGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM verification of Editorial 3D session reset, distinct template clay tone pooling,
 * single instance fallback (K > 16), LabHighlight clay handling, and asset key purity (Phase 40D-1).
 */
class Editorial3dSessionResetTest {

    private class TestMaterial(
        val id: String,
        val isOriginal: Boolean,
        var tintArgb: Int = 0
    )

    private class TestSceneGraph(
        val originalMaterials: Map<Int, List<TestMaterial>>,
        val nativeColors: Map<Pair<Int, Int>, Int> = emptyMap()
    ) : Muscle3dBackendOps<TestMaterial> {
        val boundMaterials = LinkedHashMap<Pair<Int, Int>, TestMaterial>().apply {
            for ((entity, mats) in originalMaterials) {
                mats.forEachIndexed { idx, mat -> put(entity to idx, mat) }
            }
        }
        val sceneEntities = LinkedHashSet<Int>()
        val createdTemporaryMaterials = LinkedHashSet<TestMaterial>()
        val destroyedTemporaryMaterials = LinkedHashSet<TestMaterial>()
        var lastLoggedMode: String? = null
        var lastLoggedTemplateCount: Int = 0

        override fun getPrimitiveCount(entity: Int): Int = originalMaterials[entity]?.size ?: 0

        override fun getMaterialInstanceAt(entity: Int, primitiveIndex: Int): TestMaterial? =
            boundMaterials[entity to primitiveIndex]

        override fun setMaterialInstanceAt(entity: Int, primitiveIndex: Int, material: TestMaterial) {
            assertFalse(
                "Attempted to bind destroyed material ${material.id}",
                material in destroyedTemporaryMaterials
            )
            boundMaterials[entity to primitiveIndex] = material
        }

        override fun duplicateAndTintHighlight(
            original: TestMaterial,
            name: String,
            highlightColorArgb: Int
        ): TestMaterial {
            assertTrue("Highlight copy must duplicate an original material", original.isOriginal)
            return TestMaterial(name, isOriginal = false, tintArgb = highlightColorArgb).also {
                createdTemporaryMaterials.add(it)
            }
        }

        override fun createRegionStyleInstance(
            template: TestMaterial,
            style: Muscle3dMeshStyle
        ): TestMaterial {
            assertTrue("Region style must duplicate an original material", template.isOriginal)
            return TestMaterial("region_${style.name}", isOriginal = false).also {
                createdTemporaryMaterials.add(it)
            }
        }

        override fun updateRegionStyleInstance(
            instance: TestMaterial,
            style: Muscle3dMeshStyle,
            palette: Any
        ) {
            assertFalse(instance.isOriginal)
            val p = palette as Muscle3dStylePalette
            instance.tintArgb = when (style) {
                Muscle3dMeshStyle.NEUTRAL -> p.neutralArgb ?: 0
                Muscle3dMeshStyle.PRIMARY -> p.primaryArgb
                Muscle3dMeshStyle.SECONDARY -> p.secondaryArgb
                Muscle3dMeshStyle.SELECTED -> p.selectedArgb
                else -> 0
            }
        }

        override fun createEditorialNeutralInstance(template: TestMaterial, name: String): TestMaterial {
            assertTrue("Editorial neutral instance must duplicate an original template", template.isOriginal)
            return TestMaterial(name, isOriginal = false).also {
                createdTemporaryMaterials.add(it)
            }
        }

        override fun updateEditorialNeutralInstance(
            instance: TestMaterial,
            clampedColorArgb: Int,
            palette: Any
        ) {
            assertFalse(instance.isOriginal)
            instance.tintArgb = clampedColorArgb
        }

        override fun onEditorialNeutralSetup(
            templateCount: Int,
            mode: String,
            neutralInstances: List<TestMaterial>
        ) {
            lastLoggedTemplateCount = templateCount
            lastLoggedMode = mode
        }

        override fun getNativeBaseColorArgb(entity: Int, primitiveIndex: Int): Int? =
            nativeColors[entity to primitiveIndex]

        override fun destroyMaterialInstance(material: TestMaterial) {
            assertFalse("Original gltfio material must never be destroyed", material.isOriginal)
            destroyedTemporaryMaterials.add(material)
        }

        override fun addEntityToScene(entity: Int) {
            sceneEntities.add(entity)
        }

        override fun removeEntityFromScene(entity: Int) {
            sceneEntities.remove(entity)
        }

        fun assertAllOriginalsRestoredAndZeroLiveCopies() {
            assertTrue("Scene still has attached entities: $sceneEntities", sceneEntities.isEmpty())
            assertEquals(
                "All temporary materials must be destroyed on session exit",
                createdTemporaryMaterials,
                destroyedTemporaryMaterials
            )
            for ((entity, origList) in originalMaterials) {
                origList.forEachIndexed { idx, expectedOriginal ->
                    assertSame(
                        "Entity $entity primitive $idx leaked non-original material",
                        expectedOriginal,
                        boundMaterials[entity to idx]
                    )
                }
            }
        }
    }

    private val nodeToEntity = mapOf(0 to 1, 1 to 2, 2 to 3, 3 to 4)
    private val tintedStyles = Muscle3dMeshStyle.entries.filter { it != Muscle3dMeshStyle.NEUTRAL }

    @Test
    fun checkEditorialClayAssignedInRegionStyled() {
        val origs = mapOf(
            1 to listOf(TestMaterial("orig_1", true)),
            2 to listOf(TestMaterial("orig_2", true)),
            3 to listOf(TestMaterial("orig_3", true)),
            4 to listOf(TestMaterial("orig_4", true))
        )
        val native = mapOf(
            (1 to 0) to 0xFF332211.toInt(),
            (2 to 0) to 0xFF443322.toInt(),
            (3 to 0) to 0xFF554433.toInt(),
            (4 to 0) to 0xFF665544.toInt()
        )
        val graph = TestSceneGraph(origs, native)
        val controller = Muscle3dSessionResetController<TestMaterial>()
        val palette = buildEditorialMuscle3dStylePalette(isDark = false)
        val roleArgbs = highlightedRoleArgbsForContrastGuard(palette)

        controller.applyVisibility(setOf(0, 1, 2, 3), nodeToEntity, graph)
        controller.applyRegionStyles(
            nodeIndexToEntity = nodeToEntity,
            nodeStyles = mapOf(0 to Muscle3dMeshStyle.PRIMARY, 1 to Muscle3dMeshStyle.NEUTRAL),
            palette = palette,
            tintedStyles = tintedStyles,
            ops = graph,
            useEditorialClay = true,
            clayArgb = palette.neutralArgb,
            highlightedRoleArgbs = roleArgbs,
            clampTone = { clay, nat, roles -> clampEditorialTemplateClayTone(clay, nat, roles) }
        )

        assertEquals("per_template", controller.editorialNeutralMode)
        assertEquals(4, controller.editorialNeutralTemplateCount)
        assertEquals("per_template", graph.lastLoggedMode)
        assertEquals(4, graph.lastLoggedTemplateCount)

        // Node 0 is PRIMARY (region style copy), node 1 is NEUTRAL (editorial clay copy)
        assertFalse(graph.boundMaterials[1 to 0]!!.isOriginal)
        assertFalse(graph.boundMaterials[2 to 0]!!.isOriginal)
        assertNotEquals(0, graph.boundMaterials[2 to 0]!!.tintArgb)

        // Reset cleanly
        controller.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
    }

    @Test
    fun checkSingleClayFallbackWhenKExceeds16() {
        // Build 17 distinct original materials (K = 17 > 16)
        val origs = LinkedHashMap<Int, List<TestMaterial>>()
        val mapping = LinkedHashMap<Int, Int>()
        for (i in 0 until 17) {
            val entity = i + 1
            origs[entity] = listOf(TestMaterial("orig_$entity", true))
            mapping[i] = entity
        }
        val graph = TestSceneGraph(origs)
        val controller = Muscle3dSessionResetController<TestMaterial>()
        val palette = buildEditorialMuscle3dStylePalette(isDark = false)
        val roleArgbs = highlightedRoleArgbsForContrastGuard(palette)

        controller.applyVisibility(mapping.keys.toSet(), mapping, graph)
        controller.applyRegionStyles(
            nodeIndexToEntity = mapping,
            nodeStyles = emptyMap(), // All NEUTRAL
            palette = palette,
            tintedStyles = tintedStyles,
            ops = graph,
            useEditorialClay = true,
            clayArgb = palette.neutralArgb,
            highlightedRoleArgbs = roleArgbs,
            clampTone = { clay, nat, roles -> clampEditorialTemplateClayTone(clay, nat, roles) }
        )

        assertEquals("single", controller.editorialNeutralMode)
        assertEquals(17, controller.editorialNeutralTemplateCount)
        assertNotNull(controller.editorialSingleNeutralInstance)
        assertTrue(controller.editorialNeutralByTemplate.isEmpty())
        assertEquals("single", graph.lastLoggedMode)

        // All 17 entities bound to the single clay instance
        for (i in 0 until 17) {
            val entity = i + 1
            assertSame(controller.editorialSingleNeutralInstance, graph.boundMaterials[entity to 0])
        }

        controller.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
    }

    @Test
    fun checkClassicRestorationLeavesZeroLiveCopies() {
        val origs = mapOf(
            1 to listOf(TestMaterial("orig_1", true)),
            2 to listOf(TestMaterial("orig_2", true))
        )
        val graph = TestSceneGraph(origs)
        val controller = Muscle3dSessionResetController<TestMaterial>()
        val palette = buildEditorialMuscle3dStylePalette(isDark = false)

        controller.applyVisibility(setOf(0, 1), mapOf(0 to 1, 1 to 2), graph)
        // 1. Visit in Editorial
        controller.applyRegionStyles(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            nodeStyles = mapOf(0 to Muscle3dMeshStyle.NEUTRAL),
            palette = palette,
            tintedStyles = tintedStyles,
            ops = graph,
            useEditorialClay = true,
            clayArgb = palette.neutralArgb,
            highlightedRoleArgbs = highlightedRoleArgbsForContrastGuard(palette)
        )
        assertTrue(controller.appliedEditorialActive)
        assertFalse(graph.boundMaterials[1 to 0]!!.isOriginal)

        // 2. Switch to Classic (in-place)
        controller.applyRegionStyles(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            nodeStyles = mapOf(0 to Muscle3dMeshStyle.NEUTRAL),
            palette = palette,
            tintedStyles = tintedStyles,
            ops = graph,
            useEditorialClay = false,
            clayArgb = null
        )
        assertFalse(controller.appliedEditorialActive)
        assertTrue(graph.boundMaterials[1 to 0]!!.isOriginal)
        assertTrue(controller.editorialNeutralByTemplate.isEmpty())
        assertNull(controller.editorialSingleNeutralInstance)

        controller.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
    }

    @Test
    fun checkLabHighlightAppliesClayToUnselected() {
        val origs = mapOf(
            1 to listOf(TestMaterial("orig_1", true)),
            2 to listOf(TestMaterial("orig_2", true))
        )
        val graph = TestSceneGraph(origs)
        val controller = Muscle3dSessionResetController<TestMaterial>()
        val palette = buildEditorialMuscle3dStylePalette(isDark = false)

        controller.applyVisibility(setOf(0, 1), mapOf(0 to 1, 1 to 2), graph)
        // Highlight entity 1; entity 2 should receive Editorial clay
        controller.applyLabHighlight(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            targetEntity = 1,
            highlightColorArgb = 0xFF5500.toInt(),
            ops = graph,
            useEditorialClay = true,
            clayArgb = palette.neutralArgb,
            highlightedRoleArgbs = highlightedRoleArgbsForContrastGuard(palette),
            palette = palette
        )
        assertEquals(0xFF5500.toInt(), graph.boundMaterials[1 to 0]?.tintArgb)
        assertSame(controller.editorialNeutralByTemplate[origs[2]!![0]], graph.boundMaterials[2 to 0])

        // Switch to entity 2 highlighted
        controller.applyLabHighlight(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            targetEntity = 2,
            highlightColorArgb = 0xFF8800.toInt(),
            ops = graph,
            useEditorialClay = true,
            clayArgb = palette.neutralArgb,
            highlightedRoleArgbs = highlightedRoleArgbsForContrastGuard(palette),
            palette = palette
        )
        assertEquals(0xFF8800.toInt(), graph.boundMaterials[2 to 0]?.tintArgb)
        assertSame(controller.editorialNeutralByTemplate[origs[1]!![0]], graph.boundMaterials[1 to 0])

        controller.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
    }

    @Test
    fun checkSwitchingLabHighlightToRegionStyled() {
        val origs = mapOf(
            1 to listOf(TestMaterial("orig_1", true)),
            2 to listOf(TestMaterial("orig_2", true))
        )
        val graph = TestSceneGraph(origs)
        val controller = Muscle3dSessionResetController<TestMaterial>()
        val palette = buildEditorialMuscle3dStylePalette(isDark = false)

        controller.applyVisibility(setOf(0, 1), mapOf(0 to 1, 1 to 2), graph)
        controller.applyLabHighlight(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            targetEntity = 1,
            highlightColorArgb = 0xAA0011,
            ops = graph,
            useEditorialClay = true,
            clayArgb = palette.neutralArgb,
            highlightedRoleArgbs = highlightedRoleArgbsForContrastGuard(palette),
            palette = palette
        )
        controller.restoreHighlightAndDestroyCopies(graph)
        controller.applyRegionStyles(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            nodeStyles = mapOf(0 to Muscle3dMeshStyle.SECONDARY),
            palette = palette,
            tintedStyles = tintedStyles,
            ops = graph,
            useEditorialClay = true,
            clayArgb = palette.neutralArgb,
            highlightedRoleArgbs = highlightedRoleArgbsForContrastGuard(palette)
        )

        controller.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
    }

    @Test
    fun checkLoadedAssetKeyPureAcrossThemeToggles() {
        val stateClassicLight = Muscle3dViewportState(
            glbPayload = null,
            meshes = emptyList(),
            selectedNodeIndex = null,
            visibleNodeIndices = emptySet(),
            backgroundColorArgb = 0,
            highlightColorArgb = 0,
            resetCameraTrigger = 0,
            glbAssetPath = "bodymap/model.glb",
            renderMode = Muscle3dRenderMode.LabHighlight
        )
        val stateEditorialDark = stateClassicLight.copy(
            backgroundColorArgb = Editorial3dPaletteConstants.DARK_BACKGROUND_ARGB,
            highlightColorArgb = Editorial3dPaletteConstants.DARK_SELECTED_ARGB,
            renderMode = Muscle3dRenderMode.RegionStyled(
                nodeStyles = emptyMap(),
                palette = buildEditorialMuscle3dStylePalette(isDark = true)
            )
        )
        // R3 requirement: asset key must stay pure asset identity regardless of theme/dark mode
        val keyClassic = Muscle3dEngineHolder.assetKeyFor(stateClassicLight)
        val keyEditorial = Muscle3dEngineHolder.assetKeyFor(stateEditorialDark)
        assertEquals("asset:bodymap/model.glb", keyClassic)
        assertEquals(keyClassic, keyEditorial)
    }

    @Test
    fun checkRegionStyledStudioToOriginalSwitch() {
        val origs = mapOf(
            1 to listOf(TestMaterial("orig_1", true)),
            2 to listOf(TestMaterial("orig_2", true))
        )
        val graph = TestSceneGraph(origs)
        val controller = Muscle3dSessionResetController<TestMaterial>()
        val studioPal = buildEditorialMuscle3dStylePalette(isDark = false)
        val originalPal = studioPal.copy(isEditorial = false, neutralArgb = null)
        val styles = mapOf(0 to Muscle3dMeshStyle.PRIMARY, 1 to Muscle3dMeshStyle.NEUTRAL)

        controller.applyVisibility(setOf(0, 1), mapOf(0 to 1, 1 to 2), graph)
        controller.applyRegionStyles(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            nodeStyles = styles,
            palette = studioPal,
            tintedStyles = tintedStyles,
            ops = graph,
            useEditorialClay = true,
            clayArgb = studioPal.neutralArgb,
            highlightedRoleArgbs = highlightedRoleArgbsForContrastGuard(studioPal)
        )
        val studioPrimaryMat = controller.sharedStyleInstances[Muscle3dMeshStyle.PRIMARY]!!
        assertEquals(studioPrimaryMat, graph.boundMaterials[1 to 0])
        assertTrue(controller.appliedEditorialActive)

        // Runtime switch STUDIO -> ORIGINAL must destroy Studio shared instances and recreate clean ones
        controller.applyRegionStyles(
            nodeIndexToEntity = mapOf(0 to 1, 1 to 2),
            nodeStyles = styles,
            palette = originalPal,
            tintedStyles = tintedStyles,
            ops = graph,
            useEditorialClay = false,
            clayArgb = null
        )
        assertTrue("Stale Studio style instance must be destroyed", studioPrimaryMat in graph.destroyedTemporaryMaterials)
        val originalPrimaryMat = controller.sharedStyleInstances[Muscle3dMeshStyle.PRIMARY]!!
        assertNotEquals(studioPrimaryMat, originalPrimaryMat)
        assertEquals(originalPrimaryMat, graph.boundMaterials[1 to 0])
        assertSame(origs[2]!![0], graph.boundMaterials[2 to 0])
        assertFalse(controller.appliedEditorialActive)

        controller.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
    }
}
