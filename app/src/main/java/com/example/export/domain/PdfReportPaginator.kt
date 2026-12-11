package com.example.export.domain

import com.example.workouts.domain.FigureGender
import com.example.workouts.domain.FigureSide
import com.example.workouts.domain.MuscleRegion
import com.example.progress.domain.VolumeBand

sealed interface PdfDrawElement {
    val heightPt: Float

    data class SectionTitle(
        val title: String,
        val subtitle: String? = null,
        override val heightPt: Float
    ) : PdfDrawElement

    data class Paragraph(
        val text: String,
        val isItalicOrMuted: Boolean = false,
        override val heightPt: Float,
        val isAlert: Boolean = false,
        val leftIndentPt: Float = 0f
    ) : PdfDrawElement

    data class TableHeader(
        val columns: List<PdfTableColumnSpec>,
        override val heightPt: Float
    ) : PdfDrawElement

    data class TableRow(
        val cells: List<PdfTableCell>,
        override val heightPt: Float,
        val highlightFlag: Boolean = false
    ) : PdfDrawElement

    data class CategoryHeader(
        val categoryName: String,
        override val heightPt: Float
    ) : PdfDrawElement

    data class KeyValueLine(
        val label: String,
        val value: String,
        override val heightPt: Float
    ) : PdfDrawElement

    data class SpacerBlock(
        override val heightPt: Float
    ) : PdfDrawElement

    data class MuscleFiguresAndLegend(
        val gender: FigureGender,
        val bandByRegion: Map<MuscleRegion, VolumeBand>,
        override val heightPt: Float
    ) : PdfDrawElement
}

data class PdfTableColumnSpec(
    val title: String,
    val widthPt: Float,
    val alignRight: Boolean = false
)

data class PdfTableCell(
    val text: String,
    val widthPt: Float,
    val alignRight: Boolean = false,
    val isBold: Boolean = false,
    val isAlertHighlight: Boolean = false
)

data class PdfPlacedElement(
    val topY: Float,
    val element: PdfDrawElement
)

data class PdfPlannedPage(
    val pageNumber: Int,
    val totalPages: Int,
    val sectionContext: String,
    val rangeFooterText: String,
    val elements: List<PdfPlacedElement>
)

object PdfReportPaginator {

    private const val CELL_PAD_VERTICAL_PT = 5f
    private const val CELL_PAD_HORIZONTAL_PT = 5f
    private const val BODY_TEXT_PT = 8.5f
    private const val HEADER_TEXT_PT = 8.5f
    private const val SECTION_TITLE_PT = 12f
    private const val CATEGORY_TEXT_PT = 9.5f
    private const val NOTE_TEXT_PT = 8f
    private const val FIGURES_AND_LEGEND_HEIGHT_PT = 334f

    private fun macroColsWithTargets(strings: PdfStringProvider) = listOf(
        PdfTableColumnSpec(strings.headerMetric(), 183f, alignRight = false),
        PdfTableColumnSpec(strings.headerDailyAvg(), 120f, alignRight = true),
        PdfTableColumnSpec(strings.headerTarget(), 120f, alignRight = true),
        PdfTableColumnSpec(strings.headerPercent(), 100f, alignRight = true)
    )

    private fun macroColsNoTargets(strings: PdfStringProvider) = listOf(
        PdfTableColumnSpec(strings.headerMetric(), 260f, alignRight = false),
        PdfTableColumnSpec(strings.headerDailyAvg(), 263f, alignRight = true)
    )

    private fun nutrientCols(strings: PdfStringProvider) = listOf(
        PdfTableColumnSpec(strings.headerNutrient(), 165f, alignRight = false),
        PdfTableColumnSpec(strings.headerDailyAvg(), 94f, alignRight = true),
        PdfTableColumnSpec(strings.headerTarget(), 76f, alignRight = true),
        PdfTableColumnSpec(strings.headerPercent(), 42f, alignRight = true),
        PdfTableColumnSpec(strings.headerDaysOverMax(), 84f, alignRight = true),
        PdfTableColumnSpec(strings.headerFlag(), 62f, alignRight = true)
    )

    private fun exerciseCols(strings: PdfStringProvider) = listOf(
        PdfTableColumnSpec(strings.headerNumberSign(), 28f, alignRight = false),
        PdfTableColumnSpec(strings.headerExercise(), 240f, alignRight = false),
        PdfTableColumnSpec(strings.headerSessions(), 58f, alignRight = true),
        PdfTableColumnSpec(strings.headerSets(), 52f, alignRight = true),
        PdfTableColumnSpec(strings.headerVolume(), 145f, alignRight = true)
    )

    private fun muscleRegionCols(strings: PdfStringProvider) = listOf(
        PdfTableColumnSpec(strings.headerMuscleRegion(), 253f, alignRight = false),
        PdfTableColumnSpec(strings.headerWeightedSets(), 135f, alignRight = true),
        PdfTableColumnSpec(strings.headerBand(), 135f, alignRight = true)
    )

    fun paginate(
        snapshot: PdfReportSnapshot,
        measurer: PdfTextMeasurer,
        strings: PdfStringProvider = EnglishPdfStringProvider
    ): List<PdfPlannedPage> {
        val isRtl = strings.isRtl
        val pages = mutableListOf<MutableList<PdfPlacedElement>>()
        val pageContexts = mutableListOf<String>()

        val summarySection = strings.sectionSummary()
        val nutrientSection = strings.sectionNutrientAverages()
        val workoutSection = strings.sectionTopExercises()
        val muscleSection = strings.sectionMuscleVolume()

        val logicalNutrientCols = nutrientCols(strings)
        val nutrientColsList = PdfBidiHelper.mirrorColumns(logicalNutrientCols, isRtl)
        val logicalExerciseCols = exerciseCols(strings)
        val exerciseColsList = PdfBidiHelper.mirrorColumns(logicalExerciseCols, isRtl)
        val logicalMuscleCols = muscleRegionCols(strings)
        val muscleRegionColsList = PdfBidiHelper.mirrorColumns(logicalMuscleCols, isRtl)

        var currentElements = mutableListOf<PdfPlacedElement>()
        var currentContext = summarySection
        var cursorY = PdfPageSpec.CONTENT_TOP_PT

        fun startNewPage(nextContext: String) {
            if (currentElements.isNotEmpty() || pages.isEmpty()) {
                pages.add(currentElements)
                pageContexts.add(currentContext)
            }
            currentElements = mutableListOf()
            currentContext = nextContext
            cursorY = PdfPageSpec.CONTENT_TOP_PT
        }

        fun ensureSpace(neededHeight: Float, nextContext: String) {
            if (cursorY + neededHeight > PdfPageSpec.CONTENT_BOTTOM_PT && currentElements.isNotEmpty()) {
                startNewPage(nextContext)
            }
        }

        fun addElement(element: PdfDrawElement, contextOnNewPage: String = currentContext) {
            if (cursorY + element.heightPt > PdfPageSpec.CONTENT_BOTTOM_PT && currentElements.isNotEmpty()) {
                startNewPage(contextOnNewPage)
            }
            currentElements.add(PdfPlacedElement(cursorY, element))
            cursorY += element.heightPt
        }

        // ============================================================
        // 1. SUMMARY SECTION (Page 1)
        // ============================================================
        val formattedRangeText = strings.formatDateRange(snapshot.range)
        val summaryTitle = makeSectionTitle(
            title = summarySection,
            subtitle = strings.summaryRangeSubtitle(formattedRangeText),
            measurer = measurer
        )
        addElement(summaryTitle, summarySection)

        if (snapshot.isCompletelyEmpty) {
            addElement(
                makeParagraph(strings.noDataInRange(), false, measurer),
                summarySection
            )
        } else {
            // Nutrition Summary sub-block
            addElement(
                makeKeyValueLine(
                    label = strings.sectionNutritionSummary(),
                    value = if (snapshot.hasNutritionData) {
                        strings.loggedDays(snapshot.loggedNutritionDays)
                    } else {
                        strings.noNutritionData()
                    },
                    measurer = measurer
                )
            )

            if (snapshot.hasNutritionData && snapshot.macroRows.isNotEmpty()) {
                val logicalMacroCols = if (snapshot.hasConfiguredMacroTargets) {
                    macroColsWithTargets(strings)
                } else {
                    macroColsNoTargets(strings)
                }
                val macroCols = PdfBidiHelper.mirrorColumns(logicalMacroCols, isRtl)
                val macroHeader = makeTableHeader(macroCols, measurer)
                val macroRowElements = snapshot.macroRows.map { row ->
                    val logicalCells = if (snapshot.hasConfiguredMacroTargets) {
                        listOf(
                            PdfTableCell(row.label, logicalMacroCols[0].widthPt, alignRight = false, isBold = true),
                            PdfTableCell(row.avgText, logicalMacroCols[1].widthPt, alignRight = true),
                            PdfTableCell(row.targetText, logicalMacroCols[2].widthPt, alignRight = true),
                            PdfTableCell(row.percentText, logicalMacroCols[3].widthPt, alignRight = true)
                        )
                    } else {
                        listOf(
                            PdfTableCell(row.label, logicalMacroCols[0].widthPt, alignRight = false, isBold = true),
                            PdfTableCell(row.avgText, logicalMacroCols[1].widthPt, alignRight = true)
                        )
                    }
                    makeTableRow(PdfBidiHelper.mirrorCells(logicalCells, isRtl), measurer, highlightFlag = false)
                }

                ensureSpace(
                    macroHeader.heightPt + (macroRowElements.firstOrNull()?.heightPt ?: 0f),
                    summarySection
                )
                addElement(macroHeader)
                for (r in macroRowElements) {
                    if (cursorY + r.heightPt > PdfPageSpec.CONTENT_BOTTOM_PT) {
                        startNewPage(summarySection)
                        addElement(macroHeader)
                    }
                    addElement(r)
                }
            }

            if (snapshot.orphanNutritionEntries > 0) {
                addElement(
                    makeParagraph(
                        strings.orphanEntriesWarning(snapshot.orphanNutritionEntries),
                        isItalicOrMuted = true,
                        measurer = measurer
                    )
                )
            }

            addElement(PdfDrawElement.SpacerBlock(10f))

            // Workout Summary sub-block
            addElement(
                makeKeyValueLine(
                    label = strings.sectionWorkoutSummary(),
                    value = if (snapshot.hasWorkoutData) {
                        strings.workoutSummaryLine(
                            snapshot.workoutSessionCount,
                            snapshot.workoutTotalSets,
                            snapshot.workoutTotalVolumeText
                        )
                    } else {
                        strings.noWorkoutData()
                    },
                    measurer = measurer
                )
            )
        }

        // ============================================================
        // 2. DAILY NUTRIENT AVERAGES SECTION
        // ============================================================
        addElement(PdfDrawElement.SpacerBlock(12f))
        val nutrientSectionTitle = makeSectionTitle(
            title = nutrientSection,
            subtitle = strings.nutrientSubtitle(),
            measurer = measurer
        )
        val nutrientTableHeader = makeTableHeader(nutrientColsList, measurer)

        if (!snapshot.hasNutritionData || snapshot.nutrientGroups.isEmpty()) {
            val emptyMsg = if (!snapshot.hasNutritionData) {
                strings.noNutritionData()
            } else {
                strings.noReportableNutrients()
            }
            val emptyPara = makeParagraph(emptyMsg, false, measurer)
            ensureSpace(
                nutrientSectionTitle.heightPt + emptyPara.heightPt,
                nutrientSection
            )
            currentContext = nutrientSection
            addElement(nutrientSectionTitle, nutrientSection)
            addElement(emptyPara, nutrientSection)
        } else {
            val firstGroup = snapshot.nutrientGroups.first()
            val firstGroupHeader = makeCategoryHeader(firstGroup.categoryName, measurer)
            val firstRowEl = makeNutrientRowElement(firstGroup.rows.first(), logicalNutrientCols, measurer, isRtl)

            // Never orphan section title, table header, or category header without >= 1 row
            val minStartNeeded = nutrientSectionTitle.heightPt +
                nutrientTableHeader.heightPt +
                firstGroupHeader.heightPt +
                firstRowEl.heightPt

            ensureSpace(minStartNeeded, nutrientSection)
            currentContext = nutrientSection
            addElement(nutrientSectionTitle, nutrientSection)
            addElement(nutrientTableHeader, nutrientSection)

            for (group in snapshot.nutrientGroups) {
                if (group.rows.isEmpty()) continue
                val catHeader = makeCategoryHeader(group.categoryName, measurer)
                val rowElements = group.rows.map { makeNutrientRowElement(it, logicalNutrientCols, measurer, isRtl) }

                // Category header must never be orphaned at page bottom without its first row
                if (cursorY + catHeader.heightPt + rowElements.first().heightPt > PdfPageSpec.CONTENT_BOTTOM_PT &&
                    currentElements.isNotEmpty()
                ) {
                    startNewPage(nutrientSection)
                    addElement(nutrientTableHeader)
                }
                addElement(catHeader)

                for (rowEl in rowElements) {
                    if (cursorY + rowEl.heightPt > PdfPageSpec.CONTENT_BOTTOM_PT &&
                        currentElements.isNotEmpty()
                    ) {
                        startNewPage(nutrientSection)
                        addElement(nutrientTableHeader)
                    }
                    addElement(rowEl)
                }
            }

            addElement(PdfDrawElement.SpacerBlock(4f))
            addElement(
                makeParagraph(
                    text = strings.supplementNote(),
                    isItalicOrMuted = true,
                    measurer = measurer
                ),
                nutrientSection
            )
        }

        // ============================================================
        // 3. WORKOUTS & TOP 15 EXERCISES SECTION
        // ============================================================
        addElement(PdfDrawElement.SpacerBlock(14f))
        val workoutsTitle = makeSectionTitle(
            title = workoutSection,
            subtitle = if (snapshot.hasWorkoutData) {
                strings.workoutSummaryLine(
                    snapshot.workoutSessionCount,
                    snapshot.workoutTotalSets,
                    snapshot.workoutTotalVolumeText
                )
            } else {
                null
            },
            measurer = measurer
        )

        if (!snapshot.hasWorkoutData || snapshot.topExercises.isEmpty()) {
            val emptyWorkoutPara = makeParagraph(strings.noWorkoutData(), false, measurer)
            ensureSpace(
                workoutsTitle.heightPt + emptyWorkoutPara.heightPt,
                workoutSection
            )
            currentContext = workoutSection
            addElement(workoutsTitle, workoutSection)
            addElement(emptyWorkoutPara, workoutSection)
        } else {
            val exerciseHeader = makeTableHeader(exerciseColsList, measurer)
            val exerciseRowElements = snapshot.topExercises.map { row ->
                val exerciseNameText = if (isRtl) PdfBidiHelper.wrapRtlContext(row.exerciseName) else row.exerciseName
                val volumeText = if (isRtl) PdfBidiHelper.wrapLtrRun(row.volumeText) else row.volumeText
                val logicalCells = listOf(
                    PdfTableCell(row.rank.toString(), logicalExerciseCols[0].widthPt, alignRight = false),
                    PdfTableCell(exerciseNameText, logicalExerciseCols[1].widthPt, alignRight = false, isBold = true),
                    PdfTableCell(row.sessionsCount.toString(), logicalExerciseCols[2].widthPt, alignRight = true),
                    PdfTableCell(row.setsCount.toString(), logicalExerciseCols[3].widthPt, alignRight = true),
                    PdfTableCell(volumeText, logicalExerciseCols[4].widthPt, alignRight = true)
                )
                makeTableRow(
                    cells = PdfBidiHelper.mirrorCells(logicalCells, isRtl),
                    measurer = measurer,
                    highlightFlag = false
                )
            }

            ensureSpace(
                workoutsTitle.heightPt + exerciseHeader.heightPt + exerciseRowElements.first().heightPt,
                workoutSection
            )
            currentContext = workoutSection
            addElement(workoutsTitle, workoutSection)
            addElement(exerciseHeader, workoutSection)

            for (rowEl in exerciseRowElements) {
                if (cursorY + rowEl.heightPt > PdfPageSpec.CONTENT_BOTTOM_PT &&
                    currentElements.isNotEmpty()
                ) {
                    startNewPage(workoutSection)
                    addElement(exerciseHeader)
                }
                addElement(rowEl)
            }
        }

        // ============================================================
        // 4. MUSCLE VOLUME & BODY FIGURES SECTION
        // ============================================================
        val windowStartDate = java.time.LocalDate.ofEpochDay(snapshot.muscleWindow.startEpochDay)
        val windowEndDate = java.time.LocalDate.ofEpochDay(snapshot.muscleWindow.endEpochDay)
        val muscleSubtitle = buildString {
            append(strings.muscleWindow7Day(windowStartDate.toString(), windowEndDate.toString()))
            if (snapshot.muscleVolumeSummary.unattributedSets > 0) {
                append(" · ")
                append(strings.unattributedSets(snapshot.muscleVolumeSummary.unattributedSets))
            }
        }
        val muscleTitle = makeSectionTitle(
            title = muscleSection,
            subtitle = muscleSubtitle,
            measurer = measurer
        )
        val bandByRegion = snapshot.muscleVolumeSummary.regionVolumes.associate { it.region to it.band }
        val figuresBlock = PdfDrawElement.MuscleFiguresAndLegend(
            gender = snapshot.figureGender,
            bandByRegion = bandByRegion,
            heightPt = FIGURES_AND_LEGEND_HEIGHT_PT
        )
        val muscleTableHeader = makeTableHeader(muscleRegionColsList, measurer)

        val muscleBlockMinHeight = muscleTitle.heightPt + figuresBlock.heightPt + muscleTableHeader.heightPt + 32f
        if (cursorY + muscleBlockMinHeight > PdfPageSpec.CONTENT_BOTTOM_PT && currentElements.isNotEmpty()) {
            startNewPage(muscleSection)
        } else {
            addElement(PdfDrawElement.SpacerBlock(12f))
        }
        currentContext = muscleSection
        addElement(muscleTitle, muscleSection)

        if (snapshot.muscleVolumeSummary.isEmpty) {
            addElement(
                makeParagraph(strings.noMuscleSetsWindow(), isItalicOrMuted = true, measurer = measurer),
                muscleSection
            )
        }

        addElement(figuresBlock, muscleSection)

        val muscleRows = snapshot.muscleRegionRows.map { row ->
            val regionLabel = if (isRtl) PdfBidiHelper.wrapRtlContext(row.label) else row.label
            val bandLabel = if (isRtl) PdfBidiHelper.wrapLtrRun(row.bandLabel) else row.bandLabel
            val logicalCells = listOf(
                PdfTableCell(regionLabel, logicalMuscleCols[0].widthPt, alignRight = false, isBold = true),
                PdfTableCell(row.weightedSetsText, logicalMuscleCols[1].widthPt, alignRight = true),
                PdfTableCell(bandLabel, logicalMuscleCols[2].widthPt, alignRight = true)
            )
            makeTableRow(
                cells = PdfBidiHelper.mirrorCells(logicalCells, isRtl),
                measurer = measurer,
                highlightFlag = false
            )
        }

        if (muscleRows.isNotEmpty()) {
            ensureSpace(muscleTableHeader.heightPt + muscleRows.first().heightPt, muscleSection)
            addElement(muscleTableHeader, muscleSection)
            for (rowEl in muscleRows) {
                if (cursorY + rowEl.heightPt > PdfPageSpec.CONTENT_BOTTOM_PT &&
                    currentElements.isNotEmpty()
                ) {
                    startNewPage(muscleSection)
                    addElement(muscleTableHeader)
                }
                addElement(rowEl)
            }
        }

        val obs = snapshot.observations
        if (obs != null && !snapshot.isCompletelyEmpty && obs.blocks.isNotEmpty()) {
            val obsCtx = obs.title
            val obsTitle = makeSectionTitle(obsCtx, null, measurer)
            val disclaimerEl = makeParagraph(obs.disclaimer, true, measurer)
            val blockPairs = obs.blocks.map { blk ->
                makeCategoryHeader(blk.heading, measurer) to blk.lines.map { ln ->
                    makeParagraph(ln.text, ln.tone == ObservationTone.MUTED, measurer, ln.tone == ObservationTone.ALERT, if (ln.indented) 10f else 0f)
                }
            }
            val firstPair = blockPairs.first()
            val firstBlockH = firstPair.first.heightPt + (firstPair.second.firstOrNull()?.heightPt ?: 0f)
            if (cursorY + 12f + obsTitle.heightPt + firstBlockH > PdfPageSpec.CONTENT_BOTTOM_PT && currentElements.isNotEmpty()) {
                startNewPage(obsCtx)
            } else {
                addElement(PdfDrawElement.SpacerBlock(12f), obsCtx)
            }
            currentContext = obsCtx
            addElement(obsTitle, obsCtx)
            for ((catHeader, lineEls) in blockPairs) {
                val needed = catHeader.heightPt + (lineEls.firstOrNull()?.heightPt ?: 0f)
                if (cursorY + needed > PdfPageSpec.CONTENT_BOTTOM_PT && currentElements.isNotEmpty()) startNewPage(obsCtx)
                addElement(catHeader, obsCtx)
                for (lineEl in lineEls) addElement(lineEl, obsCtx)
            }
            ensureSpace(4f + disclaimerEl.heightPt, obsCtx)
            addElement(PdfDrawElement.SpacerBlock(4f), obsCtx)
            addElement(disclaimerEl, obsCtx)
        }

        if (currentElements.isNotEmpty() || pages.isEmpty()) {
            pages.add(currentElements)
            pageContexts.add(currentContext)
        }

        val totalPages = pages.size
        val footerRange = "${strings.appNameFooter()} · $formattedRangeText"
        return pages.mapIndexed { index, elements ->
            PdfPlannedPage(
                pageNumber = index + 1,
                totalPages = totalPages,
                sectionContext = pageContexts[index],
                rangeFooterText = footerRange,
                elements = elements
            )
        }
    }

    private fun makeSectionTitle(
        title: String,
        subtitle: String?,
        measurer: PdfTextMeasurer
    ): PdfDrawElement.SectionTitle {
        val titleH = measurer.measureHeight(title, PdfPageSpec.CONTENT_WIDTH_PT, SECTION_TITLE_PT, isBold = true)
        val subH = if (subtitle != null) {
            measurer.measureHeight(subtitle, PdfPageSpec.CONTENT_WIDTH_PT, NOTE_TEXT_PT, isBold = false) + 2f
        } else {
            0f
        }
        return PdfDrawElement.SectionTitle(
            title = title,
            subtitle = subtitle,
            heightPt = titleH + subH + 8f
        )
    }

    private fun makeParagraph(
        text: String,
        isItalicOrMuted: Boolean,
        measurer: PdfTextMeasurer,
        isAlert: Boolean = false,
        leftIndentPt: Float = 0f
    ): PdfDrawElement.Paragraph {
        val h = measurer.measureHeight(text, PdfPageSpec.CONTENT_WIDTH_PT - leftIndentPt, NOTE_TEXT_PT, isBold = false)
        return PdfDrawElement.Paragraph(
            text = text,
            isItalicOrMuted = isItalicOrMuted,
            heightPt = h + 6f,
            isAlert = isAlert,
            leftIndentPt = leftIndentPt
        )
    }

    private fun makeKeyValueLine(
        label: String,
        value: String,
        measurer: PdfTextMeasurer
    ): PdfDrawElement.KeyValueLine {
        val labelH = measurer.measureHeight(label, 180f, BODY_TEXT_PT, isBold = true)
        val valueH = measurer.measureHeight(value, PdfPageSpec.CONTENT_WIDTH_PT - 186f, BODY_TEXT_PT, isBold = false)
        return PdfDrawElement.KeyValueLine(
            label = label,
            value = value,
            heightPt = maxOf(labelH, valueH) + 6f
        )
    }

    private fun makeCategoryHeader(
        categoryName: String,
        measurer: PdfTextMeasurer
    ): PdfDrawElement.CategoryHeader {
        val h = measurer.measureHeight(categoryName, PdfPageSpec.CONTENT_WIDTH_PT, CATEGORY_TEXT_PT, isBold = true)
        return PdfDrawElement.CategoryHeader(
            categoryName = categoryName,
            heightPt = h + 6f
        )
    }

    private fun makeTableHeader(
        columns: List<PdfTableColumnSpec>,
        measurer: PdfTextMeasurer
    ): PdfDrawElement.TableHeader {
        val maxH = columns.maxOfOrNull { col ->
            measurer.measureHeight(
                col.title,
                (col.widthPt - CELL_PAD_HORIZONTAL_PT).coerceAtLeast(16f),
                HEADER_TEXT_PT,
                isBold = true
            )
        } ?: HEADER_TEXT_PT
        return PdfDrawElement.TableHeader(
            columns = columns,
            heightPt = maxH + CELL_PAD_VERTICAL_PT * 2f
        )
    }

    private fun makeTableRow(
        cells: List<PdfTableCell>,
        measurer: PdfTextMeasurer,
        highlightFlag: Boolean
    ): PdfDrawElement.TableRow {
        val maxH = cells.maxOfOrNull { cell ->
            if (cell.text.isEmpty()) {
                BODY_TEXT_PT
            } else {
                measurer.measureHeight(
                    cell.text,
                    (cell.widthPt - CELL_PAD_HORIZONTAL_PT).coerceAtLeast(16f),
                    BODY_TEXT_PT,
                    isBold = cell.isBold
                )
            }
        } ?: BODY_TEXT_PT
        return PdfDrawElement.TableRow(
            cells = cells,
            heightPt = maxH + CELL_PAD_VERTICAL_PT * 1.6f,
            highlightFlag = highlightFlag
        )
    }

    private fun makeNutrientRowElement(
        row: PdfNutrientRow,
        logicalNutrientCols: List<PdfTableColumnSpec>,
        measurer: PdfTextMeasurer,
        isRtl: Boolean = false
    ): PdfDrawElement.TableRow {
        val hasFlag = row.flagText.isNotEmpty()
        val logicalCells = listOf(
            PdfTableCell(row.nameWithUnit, logicalNutrientCols[0].widthPt, alignRight = false),
            PdfTableCell(row.dailyAvgText, logicalNutrientCols[1].widthPt, alignRight = true),
            PdfTableCell(row.targetText, logicalNutrientCols[2].widthPt, alignRight = true),
            PdfTableCell(row.percentText, logicalNutrientCols[3].widthPt, alignRight = true),
            PdfTableCell(row.daysOverMaxText, logicalNutrientCols[4].widthPt, alignRight = true),
            PdfTableCell(
                text = row.flagText,
                widthPt = logicalNutrientCols[5].widthPt,
                alignRight = true,
                isBold = hasFlag,
                isAlertHighlight = hasFlag
            )
        )
        return makeTableRow(
            cells = PdfBidiHelper.mirrorCells(logicalCells, isRtl),
            measurer = measurer,
            highlightFlag = hasFlag
        )
    }
}
