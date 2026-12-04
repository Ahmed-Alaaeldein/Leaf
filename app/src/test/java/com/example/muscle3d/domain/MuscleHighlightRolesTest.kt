package com.example.muscle3d.domain

import com.example.workouts.domain.MuscleRegion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuscleHighlightRolesTest {

    @Test
    fun blendArgbAtZeroReturnsOriginalColor() {
        val original = 0xFF60A5FA.toInt()
        val neutral = 0xFFD47369.toInt()
        assertEquals(original, blendArgb(original, neutral, 0f))
    }

    @Test
    fun blendArgbAtOneReturnsNeutralWithOriginalAlpha() {
        val opaqueOriginal = 0xFFFFD400.toInt()
        val semiOriginal = 0x80FFD400.toInt()
        val neutral = 0xFFD47369.toInt()
        assertEquals(neutral, blendArgb(opaqueOriginal, neutral, 1f))
        assertEquals(0x80D47369.toInt(), blendArgb(semiOriginal, neutral, 1f))
    }

    @Test
    fun blendArgbClampsOutOfRangeAndNaNFraction() {
        val original = 0x80E10B17.toInt()
        val neutral = 0xFFD47369.toInt()
        assertEquals(original, blendArgb(original, neutral, -0.5f))
        assertEquals(original, blendArgb(original, neutral, Float.NaN))
        assertEquals(0x80D47369.toInt(), blendArgb(original, neutral, 1.5f))
    }

    @Test
    fun blendArgbPreservesAlphaAtEstimateFractions() {
        val semiBlue = 0x5A60A5FA.toInt()
        val neutral = 0xFFD47369.toInt()
        val med = blendArgb(semiBlue, neutral, ESTIMATE_BLEND_MEDIUM)
        val low = blendArgb(semiBlue, neutral, ESTIMATE_BLEND_LOW)
        assertEquals(0x5A, (med ushr 24) and 0xFF)
        assertEquals(0x5A, (low ushr 24) and 0xFF)
        assertTrue(med != semiBlue && med != neutral)
        assertTrue(low != med && low != neutral)
    }

    @Test
    fun estimateBlendConstantsMatchApprovedValues() {
        assertEquals(0f, estimateBlendFraction(SubmuscleConfidence.HIGH), 0.0001f)
        assertEquals(0.20f, ESTIMATE_BLEND_MEDIUM, 0.0001f)
        assertEquals(0.40f, ESTIMATE_BLEND_LOW, 0.0001f)
        assertEquals(ESTIMATE_BLEND_MEDIUM, estimateBlendFraction(SubmuscleConfidence.MEDIUM), 0.0001f)
        assertEquals(ESTIMATE_BLEND_LOW, estimateBlendFraction(SubmuscleConfidence.LOW), 0.0001f)
    }

    @Test
    fun resolveNodeStylesUsesStretchedWhenStretchTrue() {
        val meshes = listOf(
            GlbMeshNode(nodeIndex = 0, meshIndex = 0, rawName = "Pec.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 1, meshIndex = 1, rawName = "Biceps.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 2, meshIndex = 2, rawName = "Quad.l", triangleCount = 10)
        )
        val meshMap = Muscle3dMeshMap(
            version = 1,
            model = "test.glb",
            source = "test",
            note = "",
            regionToMeshes = mapOf(
                MuscleRegion.CHEST to listOf("Pec.l"),
                MuscleRegion.BICEPS to listOf("Biceps.l"),
                MuscleRegion.QUADRICEPS to listOf("Quad.l")
            ),
            meshToRegion = mapOf(
                "Pec.l" to MuscleRegion.CHEST,
                "Biceps.l" to MuscleRegion.BICEPS,
                "Quad.l" to MuscleRegion.QUADRICEPS
            ),
            unmappedNames = emptyList()
        )

        val stretchStyles = Muscle3dStyleResolver.resolveNodeStyles(
            meshes = meshes,
            meshMap = meshMap,
            primaryRegions = setOf(MuscleRegion.CHEST),
            secondaryRegions = setOf(MuscleRegion.BICEPS),
            selectedRegions = emptySet(),
            isStretch = true
        )
        assertEquals(Muscle3dMeshStyle.STRETCHED, stretchStyles[0])
        assertEquals(Muscle3dMeshStyle.SECONDARY, stretchStyles[1])
        assertEquals(Muscle3dMeshStyle.NEUTRAL, stretchStyles[2])

        val selectedWins = Muscle3dStyleResolver.resolveNodeStyles(
            meshes = meshes,
            meshMap = meshMap,
            primaryRegions = setOf(MuscleRegion.CHEST),
            secondaryRegions = setOf(MuscleRegion.BICEPS),
            selectedRegions = setOf(MuscleRegion.CHEST),
            isStretch = true
        )
        assertEquals(Muscle3dMeshStyle.SELECTED, selectedWins[0])
    }

    @Test
    fun resolveExactMeshesRespectsSelectedOverStretched() {
        val meshes = listOf(
            GlbMeshNode(nodeIndex = 0, meshIndex = 0, rawName = "Soleus.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 1, meshIndex = 1, rawName = "Gastroc.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 2, meshIndex = 2, rawName = "Tibialis.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 3, meshIndex = 3, rawName = "Sartorius.l", triangleCount = 10)
        )
        val styles = Muscle3dStyleResolver.resolveForExactMeshes(
            meshes = meshes,
            primaryMeshes = setOf("Soleus.l", "Gastroc.l"),
            secondaryMeshes = setOf("Tibialis.l"),
            selectedMeshes = setOf("Gastroc.l"),
            isStretch = true
        )
        assertEquals(Muscle3dMeshStyle.STRETCHED, styles[0])
        assertEquals(Muscle3dMeshStyle.SELECTED, styles[1])
        assertEquals(Muscle3dMeshStyle.SECONDARY, styles[2])
        assertEquals(Muscle3dMeshStyle.NEUTRAL, styles[3])
    }

    @Test
    fun resolveRegionStylesRemainsUnaffectedByStretch() {
        val meshes = listOf(GlbMeshNode(nodeIndex = 0, meshIndex = 0, rawName = "Pec.l", triangleCount = 10))
        val meshMap = Muscle3dMeshMap(
            version = 1,
            model = "test.glb",
            source = "test",
            note = "",
            regionToMeshes = mapOf(MuscleRegion.CHEST to listOf("Pec.l")),
            meshToRegion = mapOf("Pec.l" to MuscleRegion.CHEST),
            unmappedNames = emptyList()
        )
        val result = Muscle3dStyleResolver.resolveForRegionStyles(
            meshes = meshes,
            meshMap = meshMap,
            regionStyles = mapOf(MuscleRegion.CHEST to Muscle3dMeshStyle.VOLUME_BAND_3),
            selectedRegions = emptySet()
        )
        assertEquals(Muscle3dMeshStyle.VOLUME_BAND_3, result[0])
    }

    @Test
    fun legendReplacesPrimaryWithStretchedWhenStretch() {
        val normal = resolveExerciseMuscleLegend(
            hasPrimary = true,
            hasSecondary = true,
            isStretch = false,
            confidence = SubmuscleConfidence.HIGH
        )
        assertTrue(normal.showPrimary)
        assertFalse(normal.primaryIsStretched)
        assertTrue(normal.showSecondary)
        assertFalse(normal.showEstimateNote)

        val stretch = resolveExerciseMuscleLegend(
            hasPrimary = true,
            hasSecondary = false,
            isStretch = true,
            confidence = SubmuscleConfidence.HIGH
        )
        assertTrue(stretch.showPrimary)
        assertTrue(stretch.primaryIsStretched)
        assertFalse(stretch.showSecondary)
        assertFalse(stretch.showEstimateNote)
    }

    @Test
    fun legendShowsEstimateNoteForMediumAndLowOnly() {
        val medium = resolveExerciseMuscleLegend(
            hasPrimary = true,
            hasSecondary = false,
            isStretch = false,
            confidence = SubmuscleConfidence.MEDIUM
        )
        assertTrue(medium.showEstimateNote)

        val lowStretch = resolveExerciseMuscleLegend(
            hasPrimary = true,
            hasSecondary = true,
            isStretch = true,
            confidence = SubmuscleConfidence.LOW
        )
        assertTrue(lowStretch.primaryIsStretched)
        assertTrue(lowStretch.showEstimateNote)

        val secondaryOnlyLow = resolveExerciseMuscleLegend(
            hasPrimary = false,
            hasSecondary = true,
            isStretch = true,
            confidence = SubmuscleConfidence.LOW
        )
        assertFalse(secondaryOnlyLow.showPrimary)
        assertFalse(secondaryOnlyLow.primaryIsStretched)
        assertTrue(secondaryOnlyLow.showSecondary)
        assertTrue(secondaryOnlyLow.showEstimateNote)
    }

    @Test
    fun legendHidesEstimateNoteWhenNoHighlightedGroups() {
        val emptyLow = resolveExerciseMuscleLegend(
            hasPrimary = false,
            hasSecondary = false,
            isStretch = true,
            confidence = SubmuscleConfidence.LOW
        )
        assertFalse(emptyLow.showPrimary)
        assertFalse(emptyLow.primaryIsStretched)
        assertFalse(emptyLow.showSecondary)
        assertFalse(emptyLow.showEstimateNote)
    }

    @Test
    fun mappingKindDefaultsNormalAndMarksStretchTrue() {
        val normal = SubmuscleExerciseMapping(
            key = "GIFSET:001",
            primaryGroupIds = listOf("CHEST"),
            secondaryGroupIds = emptyList(),
            confidence = SubmuscleConfidence.HIGH
        )
        assertEquals(SubmuscleExerciseKind.NORMAL, normal.kind)
        assertFalse(normal.isStretch)

        val stretch = SubmuscleExerciseMapping(
            key = "GIFSET:002",
            primaryGroupIds = listOf("CHEST"),
            secondaryGroupIds = emptyList(),
            confidence = SubmuscleConfidence.MEDIUM,
            kind = SubmuscleExerciseKind.STRETCH
        )
        assertEquals(SubmuscleExerciseKind.STRETCH, stretch.kind)
        assertTrue(stretch.isStretch)
    }
}
