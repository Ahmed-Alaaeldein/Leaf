package com.example.export.domain

import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.MealType
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodMacros
import com.example.foods.data.FoodNutrientAmount
import com.example.foods.data.NutrientEntity
import com.example.progress.domain.VolumeBand
import com.example.progress.domain.WeeklyMuscleVolumeSummary
import com.example.progress.domain.WeeklyVolumeWindow
import com.example.settings.domain.EffectiveProfile
import com.example.settings.domain.Sex
import com.example.settings.domain.WeightUnit
import com.example.targets.domain.MacroCalculationResult
import com.example.targets.domain.ReferenceNutrient
import com.example.targets.domain.ReferenceValuesData
import com.example.targets.domain.TargetStorageData
import com.example.workouts.domain.MuscleRegion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.ceil

/**
 * Pure-JVM tests for Phase 44A Part 7B RTL/BiDi PDF layout helpers, mirroring,
 * fail-soft font language resolution, and paginator/builder RTL output.
 */
class PdfBidiAndMirroringTest {

    private val pureJvmMeasurer = object : PdfTextMeasurer {
        override fun measureHeight(
            text: String,
            maxWidthPt: Float,
            textSizePt: Float,
            isBold: Boolean
        ): Float {
            if (text.isEmpty()) return textSizePt + 2f
            val charsPerLine = (maxWidthPt / (textSizePt * 0.54f)).toInt().coerceAtLeast(1)
            val lines = ceil(text.length.toDouble() / charsPerLine).toInt().coerceAtLeast(1)
            return lines * (textSizePt + 2.5f)
        }
    }

    @Test
    fun `bidiFormatter wraps mixed runs and preserves Latin digits and decimal points`() {
        val wrappedUnit = PdfBidiHelper.wrapLtrRun("95.0 mg")
        assertTrue(wrappedUnit.contains("95.0 mg"))
        assertTrue(wrappedUnit.contains(PdfBidiHelper.LRE) && wrappedUnit.contains(PdfBidiHelper.PDF))

        val wrappedRange = PdfBidiHelper.wrapLtrRun("0.5-3.5")
        assertTrue(wrappedRange.contains("0.5-3.5"))
        assertTrue(wrappedRange.contains(PdfBidiHelper.LRE) && wrappedRange.contains(PdfBidiHelper.PDF))

        val wrappedBandTop = PdfBidiHelper.wrapLtrRun("16+")
        assertTrue(wrappedBandTop.contains("16+"))
        assertTrue(wrappedBandTop.contains(PdfBidiHelper.LRE) && wrappedBandTop.contains(PdfBidiHelper.PDF))

        val wrappedDate = PdfBidiHelper.wrapLtrRun("2026-03-01")
        assertTrue(wrappedDate.contains("2026-03-01"))
        assertTrue(wrappedDate.contains(PdfBidiHelper.LRE) && wrappedDate.contains(PdfBidiHelper.PDF))

        val arabicNutrientWithParens = "حمض الإيكوسابنتانويك (EPA)"
        val wrappedAr = PdfBidiHelper.wrapRtlContext(arabicNutrientWithParens)
        assertTrue(wrappedAr.contains("EPA"))

        val englishFoodInRtl = PdfBidiHelper.wrapRtlContext("Chicken, raw")
        assertTrue(englishFoodInRtl.contains("Chicken, raw"))
        assertTrue(englishFoodInRtl.contains(PdfBidiHelper.LRE) || englishFoodInRtl.contains(PdfBidiHelper.RLM))

        val sentence = "بلغ متوسط السعرات 2100 kcal مقابل -250 kcal في اليوم (-1.2 kg)"
        val wrappedSentence = PdfBidiHelper.wrapLtrRuns(sentence, "2100 kcal", "-250 kcal", "-1.2 kg")
        assertTrue(wrappedSentence.contains("${PdfBidiHelper.LRE}2100 kcal${PdfBidiHelper.PDF}"))
        assertTrue(wrappedSentence.contains("${PdfBidiHelper.LRE}-250 kcal${PdfBidiHelper.PDF}"))
        assertTrue(wrappedSentence.contains("${PdfBidiHelper.LRE}-1.2 kg${PdfBidiHelper.PDF}"))
        assertFalse(wrappedSentence.any { it in '\u0660'..'\u0669' || it in '\u06F0'..'\u06F9' })
    }

    @Test
    fun `mirrorColumns and mirrorCells preserve order when EN and reverse order plus flip alignRight when AR`() {
        val nutrientCols = listOf(
            PdfTableColumnSpec("Nutrient", 165f, alignRight = false),
            PdfTableColumnSpec("Daily Avg", 94f, alignRight = true),
            PdfTableColumnSpec("Target", 76f, alignRight = true),
            PdfTableColumnSpec("%", 42f, alignRight = true),
            PdfTableColumnSpec("Days over max", 84f, alignRight = true),
            PdfTableColumnSpec("Flag", 62f, alignRight = true)
        )

        assertEquals(nutrientCols, PdfBidiHelper.mirrorColumns(nutrientCols, isRtl = false))

        val mirrored = PdfBidiHelper.mirrorColumns(nutrientCols, isRtl = true)
        assertEquals(
            listOf("Flag", "Days over max", "%", "Target", "Daily Avg", "Nutrient"),
            mirrored.map { it.title }
        )
        assertEquals(listOf(62f, 84f, 42f, 76f, 94f, 165f), mirrored.map { it.widthPt })
        assertEquals(listOf(false, false, false, false, false, true), mirrored.map { it.alignRight })
        assertEquals(PdfPageSpec.CONTENT_WIDTH_PT, mirrored.sumOf { it.widthPt.toDouble() }.toFloat(), 0.001f)

        val nutrientCells = listOf(
            PdfTableCell("الصوديوم", 165f, alignRight = false, isBold = false, isAlertHighlight = false),
            PdfTableCell("2600 mg (2 يوم)", 94f, alignRight = true),
            PdfTableCell("1500 mg", 76f, alignRight = true),
            PdfTableCell("173%", 42f, alignRight = true),
            PdfTableCell("2 من 2 يوم", 84f, alignRight = true),
            PdfTableCell("أعلى من CDRR", 62f, alignRight = true, isBold = true, isAlertHighlight = true)
        )
        assertEquals(nutrientCells, PdfBidiHelper.mirrorCells(nutrientCells, isRtl = false))

        val mirroredCells = PdfBidiHelper.mirrorCells(nutrientCells, isRtl = true)
        assertEquals("أعلى من CDRR", mirroredCells.first().text)
        assertTrue(mirroredCells.first().isAlertHighlight)
        assertFalse(mirroredCells.first().alignRight)
        assertEquals("الصوديوم", mirroredCells.last().text)
        assertTrue(mirroredCells.last().alignRight)
    }

    @Test
    fun `resolveAlignment maps physical edge accurately across Arabic and English paragraph directions`() {
        // RTL paragraph in physical-right column -> ALIGN_NORMAL
        assertEquals(PdfLayoutAlignment.NORMAL, PdfBidiHelper.resolveAlignment(isParagraphRtl = true, wantPhysicalRight = true))
        // RTL paragraph in physical-left column -> ALIGN_OPPOSITE
        assertEquals(PdfLayoutAlignment.OPPOSITE, PdfBidiHelper.resolveAlignment(isParagraphRtl = true, wantPhysicalRight = false))
        // LTR paragraph ("Chest", "105%") in physical-right column -> ALIGN_OPPOSITE
        assertEquals(PdfLayoutAlignment.OPPOSITE, PdfBidiHelper.resolveAlignment(isParagraphRtl = false, wantPhysicalRight = true))
        // LTR paragraph ("0.5-3.5", "173%") in physical-left column -> ALIGN_NORMAL
        assertEquals(PdfLayoutAlignment.NORMAL, PdfBidiHelper.resolveAlignment(isParagraphRtl = false, wantPhysicalRight = false))
    }

    @Test
    fun `resolveEffectiveLanguage falls back to English PDF when Arabic fonts are unavailable`() {
        assertEquals(PdfLanguage.EN, PdfArabicFonts.resolveEffectiveLanguage(PdfLanguage.EN, fontsAvailable = false))
        assertEquals(PdfLanguage.EN, PdfArabicFonts.resolveEffectiveLanguage(PdfLanguage.EN, fontsAvailable = true))
        assertEquals(PdfLanguage.AR, PdfArabicFonts.resolveEffectiveLanguage(PdfLanguage.AR, fontsAvailable = true))
        assertEquals(PdfLanguage.EN, PdfArabicFonts.resolveEffectiveLanguage(PdfLanguage.AR, fontsAvailable = false))
    }

    @Test
    fun `arabic builder and paginator mirror all tables, preserve Flag highlight at index 0, and keep exercises and muscles English`() {
        val arabicStrings = object : PdfStringProvider {
            override val isRtl: Boolean = true
            override fun nutrientName(key: String, fallback: String): String = when (key) {
                "sodium_mg" -> "الصوديوم (ملغ)"
                else -> fallback
            }
            override fun nutrientGroupName(group: String, fallback: String): String = when (group) {
                "Minerals" -> "المعادن"
                else -> fallback
            }
            override fun reportTitle() = "تقرير اللياقة والتغذية"
            override fun appNameFooter() = PdfBidiHelper.wrapLtrRun("Workout & Fitness")
            override fun sectionSummary() = "الملخص"
            override fun sectionNutritionSummary() = "ملخص التغذية"
            override fun sectionWorkoutSummary() = "ملخص التمارين"
            override fun sectionNutrientAverages() = "المتوسطات اليومية للمغذيات"
            override fun sectionTopExercises() = "التمارين وأكثر التمارين ممارسة"
            override fun sectionMuscleVolume() = "حجم العضلات"
            override fun noDataInRange() = "لا توجد بيانات"
            override fun noNutritionData() = "التغذية: لا توجد بيانات"
            override fun noWorkoutData() = "التمارين: لا توجد بيانات"
            override fun noReportableNutrients() = "لا توجد مغذيات"
            override fun noMuscleSetsWindow() = "لا توجد مجموعات"
            override fun supplementNote() = "تشمل الإجماليات المكملات الغذائية."
            override fun muscleHeuristicLabel() = "تقدير تقريبي وليس سريرياً"
            override fun flagOverMax() = "تجاوز الحد الأقصى"
            override fun flagAboveCdrr() = PdfBidiHelper.wrapRtlContext("أعلى من CDRR")
            override fun headerMetric() = "المقياس"
            override fun headerDailyAvg() = "المتوسط اليومي"
            override fun headerTarget() = "الهدف"
            override fun headerPercent() = "%"
            override fun headerNutrient() = "المغذي"
            override fun headerDaysOverMax() = "أيام تجاوز الحد الأقصى"
            override fun headerFlag() = "التنبيه"
            override fun headerNumberSign() = "#"
            override fun headerExercise() = "التمرين"
            override fun headerSessions() = "الجلسات"
            override fun headerSets() = "المجموعات"
            override fun headerVolume() = "الحجم"
            override fun headerMuscleRegion() = "منطقة العضلة"
            override fun headerWeightedSets() = "المجموعات المرجّحة"
            override fun headerBand() = "النطاق"
            override fun macroCalories() = "السعرات الحرارية"
            override fun macroProtein() = "البروتين"
            override fun macroCarbs() = "الكربوهيدرات"
            override fun macroFat() = "الدهون"
            override fun nutrientAvgValue(amountText: String, unit: String, reportedDays: Int) =
                PdfBidiHelper.wrapLtrRuns("$amountText $unit ($reportedDays يوم)", "$amountText $unit")
            override fun daysOverMaxFormat(daysOverMax: Int, reportedDays: Int) = "$daysOverMax من $reportedDays يوم"
            override fun dateRangeTo(startText: String, endText: String) =
                "${PdfBidiHelper.wrapLtrRun(startText)} إلى ${PdfBidiHelper.wrapLtrRun(endText)}"
            override fun summaryRangeSubtitle(dateRangeText: String) = "الفترة: $dateRangeText"
            override fun loggedDays(days: Int) = "الأيام المسجلة: $days"
            override fun orphanEntriesWarning(count: Int) = "استُبعدت $count"
            override fun workoutSummaryLine(sessions: Int, sets: Int, volumeText: String) =
                "الجلسات: $sessions · المجموعات: $sets · ${PdfBidiHelper.wrapLtrRun(volumeText)}"
            override fun nutrientSubtitle() = "المتوسط اليومي لكل يوم تقرير"
            override fun muscleWindow7Day(startDateText: String, endDateText: String) =
                "نافذة 7 أيام (${PdfBidiHelper.wrapLtrRun(startDateText)} إلى ${PdfBidiHelper.wrapLtrRun(endDateText)})"
            override fun unattributedSets(count: Int) = "المجموعات غير المنسوبة: $count"
            override fun dateRangePrefix(dateRangeText: String) = "نطاق التاريخ: $dateRangeText"
            override fun pageNumber(page: Int, total: Int) = "صفحة $page من $total"
            override fun figureFront() = "أمامي"
            override fun figureBack() = "خلفي"
            override fun setsPerWeek() = "مجموعات/أسبوع:"
        }

        val day = LocalDate.of(2026, 3, 30)
        val refData = ReferenceValuesData(
            nutrients = mapOf(
                "sodium_mg" to ReferenceNutrient(
                    key = "sodium_mg",
                    type = "AI",
                    maleValues = mapOf("19-30" to 1500.0),
                    femaleValues = mapOf("19-30" to 1500.0),
                    maleUl = mapOf("19-30" to 2300.0),
                    femaleUl = mapOf("19-30" to 2300.0),
                    note = "",
                    ulScope = null,
                    ulName = "CDRR"
                )
            )
        )
        val acc = PdfNutritionAccumulator(
            effectiveProfile = EffectiveProfile(true, Sex.MALE, 28, 75.0),
            referenceData = refData,
            storedTargets = TargetStorageData(),
            effectiveCalorieTarget = 2000.0,
            macroResult = MacroCalculationResult(150.0, 30.0, 200.0, 40.0, 67.0, 30.0, 2000.0, 2000.0, false, emptyList(), false, 130.0),
            hasConfiguredMacroTargets = true,
            strings = arabicStrings
        )
        acc.acceptDay(
            dayEntries = listOf(DiaryEntryEntity(1, day.toEpochDay(), MealType.LUNCH.name, "f1", "Salty Soup", 100.0, "g", 100.0)),
            existingFoods = mapOf("f1" to FoodEntity("f1", "Salty Soup", "Soups", "CUSTOM")),
            macroMap = mapOf("f1" to FoodMacros(250.0, 12.0, 30.0, 8.0)),
            amountsByFood = listOf(FoodNutrientAmount("f1", "sodium_mg", 2600.0)),
            supplementFoodIds = emptySet(),
            nutrientsForAggregation = listOf(NutrientEntity("sodium_mg", "Sodium", "mg", "Minerals", 1, true, null))
        )

        val snapshot = PdfReportBuilder.assembleSnapshot(
            range = ExportDateRange(day.minusDays(6), day),
            nutrition = acc.build(),
            workouts = PdfWorkoutAccumulator.Result(
                workoutSessionCount = 1,
                workoutTotalSets = 4,
                workoutTotalVolumeText = "1200 kg (2646 lb)",
                topExercises = listOf(PdfExerciseVolumeRow(1, "Barbell Bench Press", 1, 4, 1200.0, "1200 kg (2646 lb)"))
            ),
            profileSex = Sex.MALE,
            muscleVolumeSummary = WeeklyMuscleVolumeSummary.empty(WeeklyVolumeWindow.last7Days(day.toEpochDay()))
        )

        assertEquals("المعادن", snapshot.nutrientGroups.single().categoryName)
        assertEquals("الصوديوم (ملغ)", snapshot.nutrientGroups.single().rows.single().nameWithUnit)
        assertEquals("السعرات الحرارية", snapshot.macroRows.first().label)
        assertEquals("Barbell Bench Press", snapshot.topExercises.single().exerciseName)
        assertEquals("Chest", snapshot.muscleRegionRows.first { it.region == MuscleRegion.CHEST }.label)

        val pages = PdfReportPaginator.paginate(snapshot, pureJvmMeasurer, arabicStrings)
        val headers = pages.flatMap { it.elements }.map { it.element }.filterIsInstance<PdfDrawElement.TableHeader>().distinct()
        assertEquals(4, headers.size)
        // 0: Macro header mirrored
        assertEquals(listOf("%", "الهدف", "المتوسط اليومي", "المقياس"), headers[0].columns.map { it.title })
        assertEquals(listOf(false, false, false, true), headers[0].columns.map { it.alignRight })
        // 1: Nutrient header mirrored
        assertEquals(
            listOf("التنبيه", "أيام تجاوز الحد الأقصى", "%", "الهدف", "المتوسط اليومي", "المغذي"),
            headers[1].columns.map { it.title }
        )
        // 2: Exercise header mirrored
        assertEquals(listOf("الحجم", "المجموعات", "الجلسات", "التمرين", "#"), headers[2].columns.map { it.title })
        // 3: Muscle header mirrored
        assertEquals(listOf("النطاق", "المجموعات المرجّحة", "منطقة العضلة"), headers[3].columns.map { it.title })

        val rows = pages.flatMap { it.elements }.map { it.element }.filterIsInstance<PdfDrawElement.TableRow>()
        val flaggedNutrientRow = rows.first { it.highlightFlag }
        // In RTL, Flag moved from index 5 to index 0
        assertTrue(flaggedNutrientRow.cells[0].text.contains("أعلى من CDRR"))
        assertTrue(flaggedNutrientRow.cells[0].isAlertHighlight)
        assertFalse(flaggedNutrientRow.cells.last().isAlertHighlight)
        assertEquals("الصوديوم (ملغ)", flaggedNutrientRow.cells.last().text)

        // Pure-JVM PdfReportWriter verification of RTL coordinates, Flag highlight at index 0, footer mirroring, and LTR figures
        data class DrawnCall(val text: String, val x: Float, val alignRight: Boolean, val colorArgb: Int, val isBold: Boolean)
        val drawnCalls = mutableListOf<DrawnCall>()
        val figurePositions = mutableListOf<Pair<com.example.workouts.domain.FigureSide, Float>>()
        val legendBandOrder = mutableListOf<Pair<VolumeBand, Float>>()

        val arWriter = PdfReportWriter(
            measurer = pureJvmMeasurer,
            strings = arabicStrings,
            targetFactory = {
                object : PdfDocumentTarget {
                    override fun startPage(pageNumber: Int, widthPt: Int, heightPt: Int): PdfPageCanvas =
                        object : PdfPageCanvas {
                            override fun drawText(text: String, x: Float, y: Float, maxWidthPt: Float, textSizePt: Float, isBold: Boolean, colorArgb: Int, alignRight: Boolean) {
                                drawnCalls.add(DrawnCall(text, x, alignRight, colorArgb, isBold))
                            }
                            override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, strokeWidthPt: Float, colorArgb: Int) = Unit
                            override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, fillColorArgb: Int?, strokeColorArgb: Int?, strokeWidthPt: Float) = Unit
                            override fun drawBandLegendSwatch(left: Float, top: Float, sizePt: Float, band: VolumeBand) {
                                legendBandOrder.add(band to left)
                            }
                            override fun drawMuscleFigure(side: com.example.workouts.domain.FigureSide, gender: com.example.workouts.domain.FigureGender, bandByRegion: Map<MuscleRegion, VolumeBand>, left: Float, top: Float, widthPt: Float, heightPt: Float) {
                                figurePositions.add(side to left)
                            }
                        }
                    override fun finishPage(page: PdfPageCanvas) = Unit
                    override fun writeTo(outputStream: java.io.OutputStream) = Unit
                    override fun close() = Unit
                }
            }
        )
        kotlinx.coroutines.runBlocking {
            arWriter.write(snapshot, java.io.ByteArrayOutputStream())
        }

        // Page 1 title & headings right-aligned
        val titleDraw = drawnCalls.first { it.text == "تقرير اللياقة والتغذية" }
        assertTrue(titleDraw.alignRight)
        // Footer mirrored: page number at left (alignRight = false), range footer at right (alignRight = true)
        val pageNumDraw = drawnCalls.first { it.text.startsWith("صفحة 1") }
        assertEquals(PdfPageSpec.CONTENT_LEFT_PT, pageNumDraw.x, 0.01f)
        assertFalse(pageNumDraw.alignRight)
        val rangeFooterDraw = drawnCalls.first { it.text.contains("Workout & Fitness") }
        assertEquals(PdfPageSpec.CONTENT_RIGHT_PT - 360f, rangeFooterDraw.x, 0.01f)
        assertTrue(rangeFooterDraw.alignRight)
        // KeyValueLine mirrored: label on right, value on left, both right-aligned
        val nutLabelDraw = drawnCalls.first { it.text == "ملخص التغذية" }
        assertEquals(PdfPageSpec.CONTENT_RIGHT_PT - 180f, nutLabelDraw.x, 0.01f)
        assertTrue(nutLabelDraw.alignRight)
        // Highlighted Flag cell at far left in RTL
        val flagDraw = drawnCalls.first { it.text.contains("أعلى من CDRR") }
        assertEquals(PdfPageSpec.CONTENT_LEFT_PT + 2.5f, flagDraw.x, 0.01f)
        assertFalse(flagDraw.alignRight)
        assertEquals(PdfReportWriter.COLOR_FLAG_HIGHLIGHT, flagDraw.colorArgb)
        assertTrue(flagDraw.isBold)
        val sodiumDraw = drawnCalls.first { it.text == "الصوديوم (ملغ)" }
        assertTrue(sodiumDraw.x > flagDraw.x)
        assertTrue(sodiumDraw.alignRight)
        assertEquals(PdfReportWriter.COLOR_INK, sodiumDraw.colorArgb)
        // Body figures & band swatches remain strictly LTR
        val frontPos = figurePositions.first { it.first == com.example.workouts.domain.FigureSide.FRONT }.second
        val backPos = figurePositions.first { it.first == com.example.workouts.domain.FigureSide.BACK }.second
        assertTrue(frontPos < backPos)
        assertEquals(
            listOf(VolumeBand.NONE, VolumeBand.BAND_1, VolumeBand.BAND_2, VolumeBand.BAND_3, VolumeBand.BAND_4),
            legendBandOrder.map { it.first }
        )
        assertTrue(legendBandOrder.zipWithNext().all { (a, b) -> a.second < b.second })
    }
}
