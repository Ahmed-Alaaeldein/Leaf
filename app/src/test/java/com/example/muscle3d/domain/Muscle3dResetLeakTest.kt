package com.example.muscle3d.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class Muscle3dResetLeakTest {

    private class FakeMaterial(
        val id: String,
        val isOriginal: Boolean,
        var tintArgb: Int = 0
    )

    private class FakeSceneGraph : Muscle3dBackendOps<FakeMaterial> {
        val originalMaterials: Map<Int, List<FakeMaterial>> = mapOf(
            1 to listOf(FakeMaterial("orig_1_p0", true), FakeMaterial("orig_1_p1", true)),
            2 to listOf(FakeMaterial("orig_2_p0", true)),
            3 to listOf(FakeMaterial("orig_3_p0", true)),
            4 to listOf(FakeMaterial("orig_4_p0", true))
        )
        val boundMaterials: MutableMap<Pair<Int, Int>, FakeMaterial> = LinkedHashMap<Pair<Int, Int>, FakeMaterial>().apply {
            for ((entity, mats) in originalMaterials) {
                mats.forEachIndexed { idx, mat -> put(entity to idx, mat) }
            }
        }
        val sceneEntities = LinkedHashSet<Int>()
        val createdTemporaryMaterials = LinkedHashSet<FakeMaterial>()
        val destroyedTemporaryMaterials = LinkedHashSet<FakeMaterial>()

        override fun getPrimitiveCount(entity: Int): Int = originalMaterials[entity]?.size ?: 0

        override fun getMaterialInstanceAt(entity: Int, primitiveIndex: Int): FakeMaterial? =
            boundMaterials[entity to primitiveIndex]

        override fun setMaterialInstanceAt(entity: Int, primitiveIndex: Int, material: FakeMaterial) {
            assertFalse(
                "Attempted to bind destroyed material ${material.id}",
                material in destroyedTemporaryMaterials
            )
            boundMaterials[entity to primitiveIndex] = material
        }

        override fun duplicateAndTintHighlight(
            original: FakeMaterial,
            name: String,
            highlightColorArgb: Int
        ): FakeMaterial {
            assertTrue("Highlight copy must duplicate an original material", original.isOriginal)
            return FakeMaterial(name, isOriginal = false, tintArgb = highlightColorArgb).also {
                createdTemporaryMaterials.add(it)
            }
        }

        override fun createRegionStyleInstance(
            template: FakeMaterial,
            style: Muscle3dMeshStyle
        ): FakeMaterial {
            assertTrue("Region style must duplicate an original material", template.isOriginal)
            return FakeMaterial("region_${style.name}", isOriginal = false).also {
                createdTemporaryMaterials.add(it)
            }
        }

        override fun updateRegionStyleInstance(
            instance: FakeMaterial,
            style: Muscle3dMeshStyle,
            palette: Any
        ) {
            assertFalse(instance.isOriginal)
            @Suppress("UNCHECKED_CAST")
            val colorMap = palette as Map<Muscle3dMeshStyle, Int>
            instance.tintArgb = colorMap[style] ?: 0
        }

        override fun destroyMaterialInstance(material: FakeMaterial) {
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
    fun workoutsToProgressToWorkoutsResetsState() {
        val graph = FakeSceneGraph()
        val paletteWorkouts = mapOf(
            Muscle3dMeshStyle.PRIMARY to 0x11AA22,
            Muscle3dMeshStyle.SELECTED to 0x22BB33
        )
        val paletteProgress = mapOf(
            Muscle3dMeshStyle.VOLUME_BAND_1 to 0x440011,
            Muscle3dMeshStyle.VOLUME_BAND_4_SELECTED to 0x550022
        )

        // Visit 1: Workouts hides node 2 & 3, marks node 0 PRIMARY and node 1 SELECTED
        val workoutsController1 = Muscle3dSessionResetController<FakeMaterial>()
        workoutsController1.applyVisibility(setOf(0, 1), nodeToEntity, graph)
        workoutsController1.applyRegionStyles(
            nodeIndexToEntity = nodeToEntity,
            nodeStyles = mapOf(0 to Muscle3dMeshStyle.PRIMARY, 1 to Muscle3dMeshStyle.SELECTED),
            palette = paletteWorkouts,
            tintedStyles = tintedStyles,
            ops = graph
        )
        assertEquals(setOf(1, 2), graph.sceneEntities)
        assertEquals(0x11AA22, graph.boundMaterials[1 to 1]?.tintArgb)
        assertEquals(0x22BB33, graph.boundMaterials[2 to 0]?.tintArgb)

        // Exit Workouts: holder stays warm, per-visit state must reset cleanly
        workoutsController1.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
        assertTrue(workoutsController1.attachedEntities.isEmpty())
        assertTrue(workoutsController1.sharedStyleInstances.isEmpty())
        assertTrue(workoutsController1.savedRegionOriginalsByEntity.isEmpty())
        assertNull(workoutsController1.appliedRegionPalette)
        assertNull(workoutsController1.appliedRegionNodeStyles)

        // Visit 2: Progress shows all 4 nodes with VOLUME_BAND_1 on node 2 and VOLUME_BAND_4_SELECTED on node 3;
        // node 0 and node 1 from Workouts must be NEUTRAL (original materials untouched).
        val progressController = Muscle3dSessionResetController<FakeMaterial>()
        progressController.applyVisibility(setOf(0, 1, 2, 3), nodeToEntity, graph)
        progressController.applyRegionStyles(
            nodeIndexToEntity = nodeToEntity,
            nodeStyles = mapOf(
                2 to Muscle3dMeshStyle.VOLUME_BAND_1,
                3 to Muscle3dMeshStyle.VOLUME_BAND_4_SELECTED
            ),
            palette = paletteProgress,
            tintedStyles = tintedStyles,
            ops = graph
        )
        assertEquals(setOf(1, 2, 3, 4), graph.sceneEntities)
        assertTrue(graph.boundMaterials[1 to 0]!!.isOriginal)
        assertTrue(graph.boundMaterials[1 to 1]!!.isOriginal)
        assertTrue(graph.boundMaterials[2 to 0]!!.isOriginal)
        assertEquals(0x440011, graph.boundMaterials[3 to 0]?.tintArgb)
        assertEquals(0x550022, graph.boundMaterials[4 to 0]?.tintArgb)

        // Exit Progress and return to Workouts with neutral/cleared filter
        progressController.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()

        val workoutsController2 = Muscle3dSessionResetController<FakeMaterial>()
        workoutsController2.applyVisibility(setOf(0, 1, 2, 3), nodeToEntity, graph)
        workoutsController2.applyRegionStyles(
            nodeIndexToEntity = nodeToEntity,
            nodeStyles = emptyMap(),
            palette = paletteWorkouts,
            tintedStyles = tintedStyles,
            ops = graph
        )
        assertEquals(setOf(1, 2, 3, 4), graph.sceneEntities)
        assertTrue(graph.boundMaterials[3 to 0]!!.isOriginal)
        assertTrue(graph.boundMaterials[4 to 0]!!.isOriginal)

        workoutsController2.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
    }

    @Test
    fun regionStyledAfterLabHighlightLeavesZeroLeaks() {
        val graph = FakeSceneGraph()
        val labController = Muscle3dSessionResetController<FakeMaterial>()
        labController.applyVisibility(setOf(0, 2), nodeToEntity, graph)
        labController.applyHighlight(targetEntity = 1, highlightColorArgb = 0x771122, ops = graph)
        assertEquals(0x771122, graph.boundMaterials[1 to 0]?.tintArgb)
        assertEquals(0x771122, graph.boundMaterials[1 to 1]?.tintArgb)

        // Change highlight to entity 3, then restore and switch to RegionStyled before exit
        labController.applyHighlight(targetEntity = 3, highlightColorArgb = 0x883344, ops = graph)
        assertTrue(graph.boundMaterials[1 to 0]!!.isOriginal)
        assertEquals(0x883344, graph.boundMaterials[3 to 0]?.tintArgb)

        labController.restoreHighlightAndDestroyCopies(graph)
        labController.applyRegionStyles(
            nodeIndexToEntity = nodeToEntity,
            nodeStyles = mapOf(1 to Muscle3dMeshStyle.SECONDARY),
            palette = mapOf(Muscle3dMeshStyle.SECONDARY to 0x995566),
            tintedStyles = tintedStyles,
            ops = graph
        )
        assertEquals(0x995566, graph.boundMaterials[2 to 0]?.tintArgb)
        assertTrue(graph.boundMaterials[3 to 0]!!.isOriginal)

        labController.resetForSessionExit(graph)
        graph.assertAllOriginalsRestoredAndZeroLiveCopies()
        assertNull(labController.highlightedEntity)
        assertEquals(0, labController.highlightedColorArgb)
        assertTrue(labController.savedOriginalMaterials.isEmpty())
        assertTrue(labController.ownedHighlightInstances.isEmpty())
    }

    @Test
    fun coordinatorKeepsAtMostOneActiveSession() {
        val coordinator = Muscle3dSessionCoordinator()
        var destroyedA = false
        var destroyedB = false
        val sessionA = Managed3dSession { destroyedA = true }
        val sessionB = Managed3dSession { destroyedB = true }

        coordinator.activate(sessionA)
        assertTrue(coordinator.hasActiveSession())
        assertSame(sessionA, coordinator.activeSessionOrNull())

        coordinator.activate(sessionB)
        assertTrue("Activating session B must destroy previous session A", destroyedA)
        assertFalse(destroyedB)
        assertSame(sessionB, coordinator.activeSessionOrNull())

        // Stale deactivate(A) must not clear active session B
        coordinator.deactivate(sessionA)
        assertSame(sessionB, coordinator.activeSessionOrNull())

        coordinator.deactivate(sessionB)
        assertFalse(coordinator.hasActiveSession())
        assertNull(coordinator.activeSessionOrNull())
    }
}
