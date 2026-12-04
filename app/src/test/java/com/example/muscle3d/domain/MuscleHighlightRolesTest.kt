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

    @Test
    fun nodeStylesStabiliserPrecedenceWithOverlap() {
        val meshes = listOf(
            GlbMeshNode(nodeIndex = 0, meshIndex = 0, rawName = "Pec.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 1, meshIndex = 1, rawName = "Biceps.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 2, meshIndex = 2, rawName = "Abs.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 3, meshIndex = 3, rawName = "Quad.l", triangleCount = 10)
        )
        val meshMap = Muscle3dMeshMap(
            version = 1,
            model = "test.glb",
            source = "test",
            note = "",
            regionToMeshes = mapOf(
                MuscleRegion.CHEST to listOf("Pec.l"),
                MuscleRegion.BICEPS to listOf("Biceps.l"),
                MuscleRegion.ABS to listOf("Abs.l"),
                MuscleRegion.QUADRICEPS to listOf("Quad.l")
            ),
            meshToRegion = mapOf(
                "Pec.l" to MuscleRegion.CHEST,
                "Biceps.l" to MuscleRegion.BICEPS,
                "Abs.l" to MuscleRegion.ABS,
                "Quad.l" to MuscleRegion.QUADRICEPS
            ),
            unmappedNames = emptyList()
        )
        // Overlap: CHEST in primary/secondary/stabiliser; BICEPS in secondary/stabiliser;
        // ABS in selected + stabiliser; QUADRICEPS only neutral
        val styles = Muscle3dStyleResolver.resolveNodeStyles(
            meshes = meshes,
            meshMap = meshMap,
            primaryRegions = setOf(MuscleRegion.CHEST),
            secondaryRegions = setOf(MuscleRegion.CHEST, MuscleRegion.BICEPS),
            selectedRegions = setOf(MuscleRegion.ABS),
            isStretch = false,
            stabiliserRegions = setOf(MuscleRegion.CHEST, MuscleRegion.BICEPS, MuscleRegion.ABS)
        )
        assertEquals(Muscle3dMeshStyle.PRIMARY, styles[0])
        assertEquals(Muscle3dMeshStyle.SECONDARY, styles[1])
        assertEquals(Muscle3dMeshStyle.SELECTED, styles[2])
        assertEquals(Muscle3dMeshStyle.NEUTRAL, styles[3])

        val pureStab = Muscle3dStyleResolver.resolveNodeStyles(
            meshes = meshes,
            meshMap = meshMap,
            primaryRegions = setOf(MuscleRegion.CHEST),
            secondaryRegions = setOf(MuscleRegion.BICEPS),
            selectedRegions = emptySet(),
            isStretch = false,
            stabiliserRegions = setOf(MuscleRegion.ABS)
        )
        assertEquals(Muscle3dMeshStyle.STABILISER, pureStab[2])
    }

    @Test
    fun exactMeshesStabiliserPrecedenceWithOverlap() {
        val meshes = listOf(
            GlbMeshNode(nodeIndex = 0, meshIndex = 0, rawName = "Pec.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 1, meshIndex = 1, rawName = "Delt.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 2, meshIndex = 2, rawName = "Rectus.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 3, meshIndex = 3, rawName = "Oblique.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 4, meshIndex = 4, rawName = "Quad.l", triangleCount = 10)
        )
        val styles = Muscle3dStyleResolver.resolveForExactMeshes(
            meshes = meshes,
            primaryMeshes = setOf("Pec.l"),
            secondaryMeshes = setOf("Pec.l", "Delt.l"),
            selectedMeshes = setOf("Rectus.l"),
            isStretch = false,
            stabiliserMeshes = setOf("Pec.l", "Delt.l", "Rectus.l", "Oblique.l")
        )
        assertEquals(Muscle3dMeshStyle.PRIMARY, styles[0])
        assertEquals(Muscle3dMeshStyle.SECONDARY, styles[1])
        assertEquals(Muscle3dMeshStyle.SELECTED, styles[2])
        assertEquals(Muscle3dMeshStyle.STABILISER, styles[3])
        assertEquals(Muscle3dMeshStyle.NEUTRAL, styles[4])
    }

    @Test
    fun stretchIgnoresStabilisersIn3dAndLegend() {
        val meshes = listOf(
            GlbMeshNode(nodeIndex = 0, meshIndex = 0, rawName = "Pec.l", triangleCount = 10),
            GlbMeshNode(nodeIndex = 1, meshIndex = 1, rawName = "Abs.l", triangleCount = 10)
        )
        val meshMap = Muscle3dMeshMap(
            version = 1,
            model = "test.glb",
            source = "test",
            note = "",
            regionToMeshes = mapOf(
                MuscleRegion.CHEST to listOf("Pec.l"),
                MuscleRegion.ABS to listOf("Abs.l")
            ),
            meshToRegion = mapOf(
                "Pec.l" to MuscleRegion.CHEST,
                "Abs.l" to MuscleRegion.ABS
            ),
            unmappedNames = emptyList()
        )

        val nodeStyles = Muscle3dStyleResolver.resolveNodeStyles(
            meshes = meshes,
            meshMap = meshMap,
            primaryRegions = setOf(MuscleRegion.CHEST),
            stabiliserRegions = setOf(MuscleRegion.ABS),
            isStretch = true
        )
        assertEquals(Muscle3dMeshStyle.STRETCHED, nodeStyles[0])
        assertEquals(Muscle3dMeshStyle.NEUTRAL, nodeStyles[1])

        val exactStyles = Muscle3dStyleResolver.resolveForExactMeshes(
            meshes = meshes,
            primaryMeshes = setOf("Pec.l"),
            stabiliserMeshes = setOf("Abs.l"),
            isStretch = true
        )
        assertEquals(Muscle3dMeshStyle.STRETCHED, exactStyles[0])
        assertEquals(Muscle3dMeshStyle.NEUTRAL, exactStyles[1])

        val legend = resolveExerciseMuscleLegend(
            hasPrimary = true,
            hasSecondary = false,
            isStretch = true,
            confidence = SubmuscleConfidence.HIGH,
            hasStabiliser = true
        )
        assertTrue(legend.primaryIsStretched)
        assertFalse(legend.showStabiliser)
    }

    @Test
    fun legendStabiliserAndEstimateNoteCases() {
        val normalHigh = resolveExerciseMuscleLegend(
            hasPrimary = true,
            hasSecondary = false,
            isStretch = false,
            confidence = SubmuscleConfidence.HIGH,
            hasStabiliser = true
        )
        assertTrue(normalHigh.showPrimary)
        assertFalse(normalHigh.showSecondary)
        assertTrue(normalHigh.showStabiliser)
        assertFalse(normalHigh.showEstimateNote)

        val stabiliserOnlyMedium = resolveExerciseMuscleLegend(
            hasPrimary = false,
            hasSecondary = false,
            isStretch = false,
            confidence = SubmuscleConfidence.MEDIUM,
            hasStabiliser = true
        )
        assertFalse(stabiliserOnlyMedium.showPrimary)
        assertFalse(stabiliserOnlyMedium.showSecondary)
        assertTrue(stabiliserOnlyMedium.showStabiliser)
        assertTrue(stabiliserOnlyMedium.showEstimateNote)

        val stretchStabiliserOnlyLow = resolveExerciseMuscleLegend(
            hasPrimary = false,
            hasSecondary = false,
            isStretch = true,
            confidence = SubmuscleConfidence.LOW,
            hasStabiliser = true
        )
        assertFalse(stretchStabiliserOnlyLow.showStabiliser)
        assertFalse(stretchStabiliserOnlyLow.showEstimateNote)
    }

    @Test
    fun mappingStabiliserDefaultsEmptyList() {
        val plain = SubmuscleExerciseMapping(
            key = "GIFSET:001",
            primaryGroupIds = listOf("CHEST"),
            secondaryGroupIds = emptyList(),
            confidence = SubmuscleConfidence.HIGH
        )
        assertTrue(plain.stabiliserGroupIds.isEmpty())

        val withStab = SubmuscleExerciseMapping(
            key = "GIFSET:003",
            primaryGroupIds = listOf("CHEST"),
            secondaryGroupIds = emptyList(),
            confidence = SubmuscleConfidence.MEDIUM,
            stabiliserGroupIds = listOf("RECTUS_ABDOMINIS", "ERECTOR_SPINAE")
        )
        assertEquals(listOf("RECTUS_ABDOMINIS", "ERECTOR_SPINAE"), withStab.stabiliserGroupIds)
    }
}
