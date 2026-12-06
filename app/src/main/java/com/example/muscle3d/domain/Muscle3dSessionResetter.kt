package com.example.muscle3d.domain

import java.util.EnumMap

/**
 * Pure-JVM abstraction over primitive material save records so highlight/style restoration logic
 * can run identically against real Filament `MaterialInstance`s and pure-Kotlin test fakes (C3).
 */
data class SavedPrimitiveMaterialHandle<Mat>(
    val primitiveIndex: Int,
    val original: Mat
)

/**
 * Backend operations used by [Muscle3dSessionResetController] to manipulate scene entities and
 * material bindings without hard-coding Filament native types in the domain module.
 */
interface Muscle3dBackendOps<Mat> {
    fun getPrimitiveCount(entity: Int): Int
    fun getMaterialInstanceAt(entity: Int, primitiveIndex: Int): Mat?
    fun setMaterialInstanceAt(entity: Int, primitiveIndex: Int, material: Mat)
    fun duplicateAndTintHighlight(original: Mat, name: String, highlightColorArgb: Int): Mat
    fun createRegionStyleInstance(template: Mat, style: Muscle3dMeshStyle): Mat
    fun updateRegionStyleInstance(instance: Mat, style: Muscle3dMeshStyle, palette: Any)
    fun destroyMaterialInstance(material: Mat)
    fun addEntityToScene(entity: Int)
    fun removeEntityFromScene(entity: Int)
}

/**
 * Owns per-visit mutable scene bindings (entity visibility, Lab highlight duplicates, and
 * RegionStyled shared material instances) and guarantees complete deterministic reset on exit
 * so no per-screen state leaks across retained-engine holder reuses (C3).
 */
class Muscle3dSessionResetController<Mat> {
    val attachedEntities = LinkedHashSet<Int>()

    var highlightedEntity: Int? = null
        private set
    var highlightedColorArgb: Int = 0
        private set
    val savedOriginalMaterials = mutableListOf<SavedPrimitiveMaterialHandle<Mat>>()
    val ownedHighlightInstances = mutableListOf<Mat>()

    val savedRegionOriginalsByEntity = LinkedHashMap<Int, List<SavedPrimitiveMaterialHandle<Mat>>>()
    val sharedStyleInstances = EnumMap<Muscle3dMeshStyle, Mat>(Muscle3dMeshStyle::class.java)
    var appliedRegionPalette: Any? = null
        private set
    var appliedRegionNodeStyles: Map<Int, Muscle3dMeshStyle>? = null
        private set

    fun applyVisibility(
        visibleNodeIndices: Set<Int>,
        nodeIndexToEntity: Map<Int, Int>,
        ops: Muscle3dBackendOps<Mat>
    ) {
        val desiredEntities = LinkedHashSet<Int>(visibleNodeIndices.size)
        for (nodeIdx in visibleNodeIndices) {
            nodeIndexToEntity[nodeIdx]?.let { desiredEntities.add(it) }
        }

        val toRemove = attachedEntities.filter { it !in desiredEntities }
        for (entity in toRemove) {
            ops.removeEntityFromScene(entity)
            attachedEntities.remove(entity)
        }

        val toAdd = desiredEntities.filter { it !in attachedEntities }
        for (entity in toAdd) {
            ops.addEntityToScene(entity)
            attachedEntities.add(entity)
        }
    }

    fun applyHighlight(
        targetEntity: Int?,
        highlightColorArgb: Int,
        ops: Muscle3dBackendOps<Mat>
    ) {
        if (targetEntity == highlightedEntity && highlightColorArgb == highlightedColorArgb) {
            return
        }

        restoreHighlightAndDestroyCopies(ops)

        if (targetEntity == null) return

        val primitiveCount = ops.getPrimitiveCount(targetEntity)
        if (primitiveCount <= 0) return

        for (primIndex in 0 until primitiveCount) {
            val original = ops.getMaterialInstanceAt(targetEntity, primIndex) ?: continue
            savedOriginalMaterials.add(SavedPrimitiveMaterialHandle(primIndex, original))

            val copy = ops.duplicateAndTintHighlight(
                original = original,
                name = "muscle3d_highlight_$primIndex",
                highlightColorArgb = highlightColorArgb
            )
            ops.setMaterialInstanceAt(targetEntity, primIndex, copy)
            ownedHighlightInstances.add(copy)
        }

        highlightedEntity = targetEntity
        highlightedColorArgb = highlightColorArgb
    }

    fun restoreHighlightAndDestroyCopies(ops: Muscle3dBackendOps<Mat>) {
        val prevEntity = highlightedEntity
        if (prevEntity != null) {
            val primCount = ops.getPrimitiveCount(prevEntity)
            if (primCount > 0) {
                for (saved in savedOriginalMaterials) {
                    ops.setMaterialInstanceAt(prevEntity, saved.primitiveIndex, saved.original)
                }
            }
        }
        savedOriginalMaterials.clear()

        for (copy in ownedHighlightInstances) {
            ops.destroyMaterialInstance(copy)
        }
        ownedHighlightInstances.clear()
        highlightedEntity = null
        highlightedColorArgb = 0
    }

    fun applyRegionStyles(
        nodeIndexToEntity: Map<Int, Int>,
        nodeStyles: Map<Int, Muscle3dMeshStyle>,
        palette: Any,
        tintedStyles: List<Muscle3dMeshStyle>,
        ops: Muscle3dBackendOps<Mat>
    ) {
        if (sharedStyleInstances.isEmpty()) {
            var template: Mat? = null
            for (entity in nodeIndexToEntity.values) {
                val primCount = ops.getPrimitiveCount(entity)
                if (primCount <= 0) continue
                val originals = ArrayList<SavedPrimitiveMaterialHandle<Mat>>(primCount)
                for (primIndex in 0 until primCount) {
                    val original = ops.getMaterialInstanceAt(entity, primIndex) ?: continue
                    if (template == null) {
                        template = original
                    }
                    originals.add(SavedPrimitiveMaterialHandle(primIndex, original))
                }
                savedRegionOriginalsByEntity[entity] = originals
            }
            val baseTemplate = template ?: return
            for (style in tintedStyles) {
                sharedStyleInstances[style] = ops.createRegionStyleInstance(baseTemplate, style)
            }
            appliedRegionPalette = null
            appliedRegionNodeStyles = null
        }

        if (appliedRegionPalette != palette) {
            for (style in Muscle3dMeshStyle.entries) {
                val instance = sharedStyleInstances[style] ?: continue
                ops.updateRegionStyleInstance(instance, style, palette)
            }
            appliedRegionPalette = palette
        }

        if (appliedRegionNodeStyles != nodeStyles) {
            val previousStyles = appliedRegionNodeStyles
            for ((nodeIndex, entity) in nodeIndexToEntity) {
                val newStyle = nodeStyles[nodeIndex] ?: Muscle3dMeshStyle.NEUTRAL
                val prevStyle = previousStyles?.get(nodeIndex) ?: Muscle3dMeshStyle.NEUTRAL
                if (previousStyles != null && newStyle == prevStyle) continue

                val primCount = ops.getPrimitiveCount(entity)
                if (primCount <= 0) continue

                if (newStyle == Muscle3dMeshStyle.NEUTRAL) {
                    if (prevStyle != Muscle3dMeshStyle.NEUTRAL) {
                        val originals = savedRegionOriginalsByEntity[entity].orEmpty()
                        for (saved in originals) {
                            ops.setMaterialInstanceAt(entity, saved.primitiveIndex, saved.original)
                        }
                    }
                } else {
                    val instance = sharedStyleInstances[newStyle] ?: continue
                    for (primIndex in 0 until primCount) {
                        ops.setMaterialInstanceAt(entity, primIndex, instance)
                    }
                }
            }
            appliedRegionNodeStyles = nodeStyles
        }
    }

    fun restoreRegionStylesAndDestroyShared(ops: Muscle3dBackendOps<Mat>) {
        if (savedRegionOriginalsByEntity.isNotEmpty()) {
            for ((entity, originals) in savedRegionOriginalsByEntity) {
                val primCount = ops.getPrimitiveCount(entity)
                if (primCount > 0) {
                    for (saved in originals) {
                        ops.setMaterialInstanceAt(entity, saved.primitiveIndex, saved.original)
                    }
                }
            }
            savedRegionOriginalsByEntity.clear()
        }
        for (instance in sharedStyleInstances.values) {
            ops.destroyMaterialInstance(instance)
        }
        sharedStyleInstances.clear()
        appliedRegionPalette = null
        appliedRegionNodeStyles = null
    }

    fun detachAllEntitiesFromScene(ops: Muscle3dBackendOps<Mat>) {
        for (entity in attachedEntities) {
            ops.removeEntityFromScene(entity)
        }
        attachedEntities.clear()
    }

    /**
     * Complete per-visit reset executed on tab/screen exit while the underlying Filament Engine
     * and glTF asset remain retained in the process holder.
     */
    fun resetForSessionExit(ops: Muscle3dBackendOps<Mat>) {
        restoreHighlightAndDestroyCopies(ops)
        restoreRegionStylesAndDestroyShared(ops)
        detachAllEntitiesFromScene(ops)
    }
}
