package com.example.muscle3d.domain

import java.util.EnumMap
import java.util.IdentityHashMap

data class SavedPrimitiveMaterialHandle<Mat>(val primitiveIndex: Int, val original: Mat)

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
    fun getNativeBaseColorArgb(entity: Int, primitiveIndex: Int): Int? = null
    fun createEditorialNeutralInstance(template: Mat, name: String): Mat =
        createRegionStyleInstance(template, Muscle3dMeshStyle.NEUTRAL)
    fun updateEditorialNeutralInstance(instance: Mat, clampedColorArgb: Int, palette: Any) =
        updateRegionStyleInstance(instance, Muscle3dMeshStyle.NEUTRAL, palette)
    fun onEditorialNeutralSetup(templateCount: Int, mode: String, neutralInstances: List<Mat>) {}
}

/**
 * Owns per-visit mutable scene bindings (visibility, Lab highlight duplicates, RegionStyled shared
 * material instances, and Editorial clay neutral instances) and guarantees complete deterministic
 * reset on exit so no per-screen state leaks across holder reuses (C3).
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

    val editorialNeutralByTemplate = IdentityHashMap<Mat, Mat>()
    private val editorialTemplateSamplePrim = IdentityHashMap<Mat, Pair<Int, Int>>()
    private val orderedDistinctTemplates = ArrayList<Mat>()
    var editorialSingleNeutralInstance: Mat? = null
        private set
    var editorialNeutralTemplateCount: Int = 0
        private set
    var editorialNeutralMode: String = "single"
        private set
    var appliedEditorialActive: Boolean = false
        private set
    var appliedEditorialNeutralPalette: Any? = null
        private set
    private var appliedHighlightEditorial: Boolean = false

    fun applyVisibility(
        visibleNodeIndices: Set<Int>,
        nodeIndexToEntity: Map<Int, Int>,
        ops: Muscle3dBackendOps<Mat>
    ) {
        val desiredEntities = LinkedHashSet<Int>(visibleNodeIndices.size)
        for (nodeIdx in visibleNodeIndices) nodeIndexToEntity[nodeIdx]?.let { desiredEntities.add(it) }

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
        if (targetEntity == highlightedEntity && highlightColorArgb == highlightedColorArgb) return
        restoreHighlightAndDestroyCopies(ops)
        if (targetEntity == null) return

        val primitiveCount = ops.getPrimitiveCount(targetEntity)
        if (primitiveCount <= 0) return

        val savedForTarget = savedRegionOriginalsByEntity[targetEntity]
        for (primIndex in 0 until primitiveCount) {
            val original = savedForTarget?.firstOrNull { it.primitiveIndex == primIndex }?.original
                ?: ops.getMaterialInstanceAt(targetEntity, primIndex)
                ?: continue
            savedOriginalMaterials.add(SavedPrimitiveMaterialHandle(primIndex, original))
            val copy = ops.duplicateAndTintHighlight(original, "muscle3d_highlight_$primIndex", highlightColorArgb)
            ops.setMaterialInstanceAt(targetEntity, primIndex, copy)
            ownedHighlightInstances.add(copy)
        }
        highlightedEntity = targetEntity
        highlightedColorArgb = highlightColorArgb
    }

    fun applyLabHighlight(
        nodeIndexToEntity: Map<Int, Int>,
        targetEntity: Int?,
        highlightColorArgb: Int,
        ops: Muscle3dBackendOps<Mat>,
        useEditorialClay: Boolean = false,
        clayArgb: Int? = null,
        highlightedRoleArgbs: List<Int> = emptyList(),
        palette: Any? = null,
        clampTone: (Int, Int?, List<Int>) -> Int = { base, _, _ -> base }
    ) {
        val prevHighlighted = highlightedEntity
        val editorialChanged = useEditorialClay != appliedEditorialActive

        if (useEditorialClay && clayArgb != null && palette != null) {
            ensureOriginalsSaved(nodeIndexToEntity, ops)
            ensureAndUpdateEditorialNeutrals(clayArgb, highlightedRoleArgbs, palette, clampTone, ops)
            if (editorialChanged && appliedHighlightEditorial != useEditorialClay && targetEntity == highlightedEntity && targetEntity != null) {
                restoreHighlightAndDestroyCopies(ops)
            }
            applyHighlight(targetEntity, highlightColorArgb, ops)
            appliedHighlightEditorial = true
            for (entity in nodeIndexToEntity.values) {
                if (entity == highlightedEntity) continue
                if (editorialChanged || entity == prevHighlighted) {
                    bindEntityNeutral(entity, useEditorialClay = true, ops = ops)
                }
            }
            appliedEditorialActive = true
        } else {
            if (appliedEditorialActive) {
                for (entity in nodeIndexToEntity.values) {
                    if (entity != highlightedEntity) {
                        bindEntityNeutral(entity, useEditorialClay = false, ops = ops)
                    }
                }
                destroyEditorialNeutralInstances(ops)
                if (sharedStyleInstances.isEmpty() && highlightedEntity == null) {
                    savedRegionOriginalsByEntity.clear()
                }
                appliedEditorialActive = false
            }
            if (editorialChanged && targetEntity == highlightedEntity && targetEntity != null) {
                restoreHighlightAndDestroyCopies(ops)
            }
            applyHighlight(targetEntity, highlightColorArgb, ops)
            appliedHighlightEditorial = false
            if (savedRegionOriginalsByEntity.isNotEmpty() && sharedStyleInstances.isEmpty()) {
                savedRegionOriginalsByEntity.clear()
            }
        }
    }

    fun restoreHighlightAndDestroyCopies(ops: Muscle3dBackendOps<Mat>) {
        val prevEntity = highlightedEntity
        if (prevEntity != null && ops.getPrimitiveCount(prevEntity) > 0) {
            for (saved in savedOriginalMaterials) {
                ops.setMaterialInstanceAt(prevEntity, saved.primitiveIndex, saved.original)
            }
        }
        savedOriginalMaterials.clear()
        for (copy in ownedHighlightInstances) {
            ops.destroyMaterialInstance(copy)
        }
        ownedHighlightInstances.clear()
        highlightedEntity = null
        highlightedColorArgb = 0
        appliedHighlightEditorial = false
    }

    fun applyRegionStyles(
        nodeIndexToEntity: Map<Int, Int>,
        nodeStyles: Map<Int, Muscle3dMeshStyle>,
        palette: Any,
        tintedStyles: List<Muscle3dMeshStyle>,
        ops: Muscle3dBackendOps<Mat>,
        useEditorialClay: Boolean = false,
        clayArgb: Int? = null,
        highlightedRoleArgbs: List<Int> = emptyList(),
        clampTone: (Int, Int?, List<Int>) -> Int = { base, _, _ -> base }
    ) {
        ensureOriginalsSaved(nodeIndexToEntity, ops)
        val prevEditorial = appliedEditorialActive
        val editorialChanged = useEditorialClay != prevEditorial
        if (editorialChanged && sharedStyleInstances.isNotEmpty()) {
            for (instance in sharedStyleInstances.values) ops.destroyMaterialInstance(instance)
            sharedStyleInstances.clear()
            appliedRegionPalette = null
            appliedRegionNodeStyles = null
        }
        if (sharedStyleInstances.isEmpty()) {
            val baseTemplate = orderedDistinctTemplates.firstOrNull() ?: return
            for (style in tintedStyles) {
                sharedStyleInstances[style] = ops.createRegionStyleInstance(baseTemplate, style)
            }
            appliedRegionPalette = null
            appliedRegionNodeStyles = null
        }

        if (useEditorialClay && clayArgb != null) {
            ensureAndUpdateEditorialNeutrals(clayArgb, highlightedRoleArgbs, palette, clampTone, ops)
        }

        if (appliedRegionPalette != palette) {
            for (style in Muscle3dMeshStyle.entries) {
                val instance = sharedStyleInstances[style] ?: continue
                ops.updateRegionStyleInstance(instance, style, palette)
            }
            appliedRegionPalette = palette
        }

        if (editorialChanged || appliedRegionNodeStyles != nodeStyles) {
            val previousStyles = appliedRegionNodeStyles
            for ((nodeIndex, entity) in nodeIndexToEntity) {
                val newStyle = nodeStyles[nodeIndex] ?: Muscle3dMeshStyle.NEUTRAL
                val prevStyle = previousStyles?.get(nodeIndex) ?: Muscle3dMeshStyle.NEUTRAL
                if (!editorialChanged && previousStyles != null && newStyle == prevStyle) continue

                val primCount = ops.getPrimitiveCount(entity)
                if (primCount <= 0) continue

                if (newStyle == Muscle3dMeshStyle.NEUTRAL) {
                    if (editorialChanged || prevStyle != Muscle3dMeshStyle.NEUTRAL) {
                        bindEntityNeutral(entity, useEditorialClay = useEditorialClay && clayArgb != null, ops = ops)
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

        if (prevEditorial && !useEditorialClay) {
            destroyEditorialNeutralInstances(ops)
        }
        appliedEditorialActive = useEditorialClay && clayArgb != null
    }

    fun restoreRegionStylesAndDestroyShared(ops: Muscle3dBackendOps<Mat>) {
        if (savedRegionOriginalsByEntity.isNotEmpty()) {
            for ((entity, originals) in savedRegionOriginalsByEntity) {
                if (ops.getPrimitiveCount(entity) > 0) {
                    for (saved in originals) {
                        ops.setMaterialInstanceAt(entity, saved.primitiveIndex, saved.original)
                    }
                }
            }
            savedRegionOriginalsByEntity.clear()
        }
        for (instance in sharedStyleInstances.values) ops.destroyMaterialInstance(instance)
        sharedStyleInstances.clear()
        destroyEditorialNeutralInstances(ops)
        orderedDistinctTemplates.clear()
        editorialTemplateSamplePrim.clear()
        appliedRegionPalette = null
        appliedRegionNodeStyles = null
        appliedEditorialActive = false
    }

    fun detachAllEntitiesFromScene(ops: Muscle3dBackendOps<Mat>) {
        for (entity in attachedEntities) ops.removeEntityFromScene(entity)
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

    private fun ensureOriginalsSaved(
        nodeIndexToEntity: Map<Int, Int>,
        ops: Muscle3dBackendOps<Mat>
    ) {
        if (savedRegionOriginalsByEntity.isNotEmpty()) return
        orderedDistinctTemplates.clear()
        editorialTemplateSamplePrim.clear()
        for (entity in nodeIndexToEntity.values) {
            val primCount = ops.getPrimitiveCount(entity)
            if (primCount <= 0) continue
            val originals = ArrayList<SavedPrimitiveMaterialHandle<Mat>>(primCount)
            for (primIndex in 0 until primCount) {
                val original = ops.getMaterialInstanceAt(entity, primIndex) ?: continue
                originals.add(SavedPrimitiveMaterialHandle(primIndex, original))
                if (!editorialTemplateSamplePrim.containsKey(original)) {
                    editorialTemplateSamplePrim[original] = entity to primIndex
                    orderedDistinctTemplates.add(original)
                }
            }
            savedRegionOriginalsByEntity[entity] = originals
        }
    }

    private fun ensureAndUpdateEditorialNeutrals(
        clayArgb: Int,
        highlightedRoleArgbs: List<Int>,
        palette: Any,
        clampTone: (Int, Int?, List<Int>) -> Int,
        ops: Muscle3dBackendOps<Mat>
    ) {
        val k = orderedDistinctTemplates.size
        if (k == 0) return
        val singleMode = k > MAX_DISTINCT_NEUTRAL_TEMPLATES
        val needsCreate = if (singleMode) {
            editorialSingleNeutralInstance == null
        } else {
            editorialNeutralByTemplate.isEmpty()
        }

        if (needsCreate) {
            editorialNeutralTemplateCount = k
            if (singleMode) {
                editorialNeutralMode = "single"
                val single = ops.createEditorialNeutralInstance(
                    orderedDistinctTemplates.first(),
                    "muscle3d_editorial_clay_single"
                )
                editorialSingleNeutralInstance = single
                ops.onEditorialNeutralSetup(k, editorialNeutralMode, listOf(single))
            } else {
                editorialNeutralMode = "per_template"
                val created = ArrayList<Mat>(k)
                orderedDistinctTemplates.forEachIndexed { idx, template ->
                    val inst = ops.createEditorialNeutralInstance(
                        template,
                        "muscle3d_editorial_clay_$idx"
                    )
                    editorialNeutralByTemplate[template] = inst
                    created.add(inst)
                }
                ops.onEditorialNeutralSetup(k, editorialNeutralMode, created)
            }
            appliedEditorialNeutralPalette = null
        }

        if (appliedEditorialNeutralPalette != palette) {
            val single = editorialSingleNeutralInstance
            if (single != null) {
                ops.updateEditorialNeutralInstance(single, clayArgb, palette)
            } else {
                for (template in orderedDistinctTemplates) {
                    val inst = editorialNeutralByTemplate[template] ?: continue
                    val sample = editorialTemplateSamplePrim[template]
                    val nativeArgb = sample?.let { (e, p) -> ops.getNativeBaseColorArgb(e, p) }
                    val clampedArgb = clampTone(clayArgb, nativeArgb, highlightedRoleArgbs)
                    ops.updateEditorialNeutralInstance(inst, clampedArgb, palette)
                }
            }
            appliedEditorialNeutralPalette = palette
        }
    }

    private fun bindEntityNeutral(
        entity: Int,
        useEditorialClay: Boolean,
        ops: Muscle3dBackendOps<Mat>
    ) {
        val originals = savedRegionOriginalsByEntity[entity].orEmpty()
        for (saved in originals) {
            val targetMat = if (useEditorialClay) {
                editorialSingleNeutralInstance ?: editorialNeutralByTemplate[saved.original] ?: saved.original
            } else {
                saved.original
            }
            ops.setMaterialInstanceAt(entity, saved.primitiveIndex, targetMat)
        }
    }

    private fun destroyEditorialNeutralInstances(ops: Muscle3dBackendOps<Mat>) {
        editorialSingleNeutralInstance?.let { ops.destroyMaterialInstance(it) }
        editorialSingleNeutralInstance = null
        for (instance in editorialNeutralByTemplate.values) {
            ops.destroyMaterialInstance(instance)
        }
        editorialNeutralByTemplate.clear()
        editorialNeutralTemplateCount = 0
        editorialNeutralMode = "single"
        appliedEditorialNeutralPalette = null
    }

    companion object {
        const val MAX_DISTINCT_NEUTRAL_TEMPLATES: Int = 16
    }
}
