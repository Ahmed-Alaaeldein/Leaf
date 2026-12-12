package com.example.export.domain

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.customfoods.data.CustomFoodDatabase
import com.example.customfoods.data.DefaultCustomFoodsRepository
import com.example.diary.data.DefaultDiaryRepository
import com.example.diary.data.DiaryEntryEntity
import com.example.diary.data.MealType
import com.example.diary.data.UserDatabase
import com.example.foods.data.DefaultFoodsRepository
import com.example.foods.data.FoodDatabase
import com.example.foods.data.FoodEntity
import com.example.foods.data.FoodFtsEntity
import com.example.foods.data.FoodNutrientEntity
import com.example.foods.data.NutrientEntity
import com.example.foods.data.RoutingFoodsRepository
import com.example.progress.domain.VolumeBand
import com.example.settings.data.DefaultAppSettings
import com.example.targets.data.DefaultNutrientTargetsRepository
import com.example.targets.data.DefaultReferenceValuesRepository
import com.example.workoutlog.data.DefaultWorkoutLogRepository
import com.example.workouts.data.AssetPackReader
import com.example.workouts.data.DefaultExerciseRepository
import com.example.workouts.data.ExerciseDatabase
import com.example.workouts.data.ExerciseImporter
import com.example.workouts.data.ExerciseRecordEntity
import com.example.workouts.domain.FigureGender
import com.example.workouts.domain.FigureSide
import com.example.workouts.domain.MuscleRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ArabicPdfRenderingFallbackTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var userDb: UserDatabase
    private lateinit var foodDb: FoodDatabase
    private lateinit var customFoodDb: CustomFoodDatabase
    private lateinit var exerciseDb: ExerciseDatabase

    private lateinit var diaryRepository: DefaultDiaryRepository
    private lateinit var customFoodsRepository: DefaultCustomFoodsRepository
    private lateinit var foodsRepository: RoutingFoodsRepository
    private lateinit var workoutLogRepository: DefaultWorkoutLogRepository
    private lateinit var exerciseRepository: DefaultExerciseRepository
    private lateinit var appSettings: DefaultAppSettings
    private lateinit var referenceValuesRepository: DefaultReferenceValuesRepository
    private lateinit var nutrientTargetsRepository: DefaultNutrientTargetsRepository

    private val fixedToday = LocalDate.of(2026, 3, 30)
    private val fixedClock = Clock.fixed(
        fixedToday.atStartOfDay(ZoneOffset.UTC).toInstant(),
        ZoneOffset.UTC
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("nutrient_targets", Context.MODE_PRIVATE).edit().clear().commit()

        userDb = Room.inMemoryDatabaseBuilder(context, UserDatabase::class.java)
            .addCallback(UserDatabase.DB_CALLBACK)
            .allowMainThreadQueries()
            .build()
        foodDb = Room.inMemoryDatabaseBuilder(context, FoodDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        customFoodDb = Room.inMemoryDatabaseBuilder(context, CustomFoodDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        exerciseDb = Room.inMemoryDatabaseBuilder(context, ExerciseDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        diaryRepository = DefaultDiaryRepository(userDb.diaryDao())
        customFoodsRepository = DefaultCustomFoodsRepository(customFoodDb.customFoodDao())
        foodsRepository = RoutingFoodsRepository(
            defaultFoodsRepository = DefaultFoodsRepository(context, foodDb),
            customFoodsRepository = customFoodsRepository,
            foodDao = foodDb.foodDao()
        )
        workoutLogRepository = DefaultWorkoutLogRepository(userDb.workoutLogDao())
        val noopReader = object : AssetPackReader {
            override fun listPackFolders(): List<String> = emptyList()
            override fun readManifest(folder: String): String? = null
            override fun openExercisesStream(folder: String): InputStream? = null
            override fun mediaExists(folder: String, mediaFolder: String, fileName: String): Boolean = false
        }
        exerciseRepository = DefaultExerciseRepository(
            exerciseDao = exerciseDb.exerciseDao(),
            importer = ExerciseImporter(exerciseDb.exerciseDao(), noopReader)
        )
        appSettings = DefaultAppSettings(context)
        referenceValuesRepository = DefaultReferenceValuesRepository(context)
        nutrientTargetsRepository = DefaultNutrientTargetsRepository(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        userDb.close()
        foodDb.close()
        customFoodDb.close()
        exerciseDb.close()
    }

    @Test
    fun `arabic strings provider resolves Arabic PDF headings, Arabic nutrients, English muscle names, and Latin numerals`() {
        val arProvider = AndroidPdfStringProvider(context) { PdfLanguage.AR }
        assertTrue(arProvider.isRtl)
        assertEquals("تقرير اللياقة والتغذية", arProvider.reportTitle())
        assertEquals("فيتامين ج", arProvider.nutrientName("vitamin_c_mg", "Vitamin C"))
        assertEquals("فيتامين د", arProvider.nutrientName("vitamin_d_ug", "Vitamin D"))
        assertEquals("الفيتامينات", arProvider.nutrientGroupName("Vitamins"))
        val pageOneOfThree = arProvider.pageNumber(1, 3)
        assertTrue(pageOneOfThree.contains("1") && pageOneOfThree.contains("3"))
        assertFalse(pageOneOfThree.any { it in '\u0660'..'\u0669' })

        val obsResolver = AndroidPdfObservationTextResolver(context) { PdfLanguage.AR }
        assertEquals("Chest", obsResolver.regionLabel(MuscleRegion.CHEST))
        assertEquals("Quads", obsResolver.regionLabel(MuscleRegion.QUADRICEPS))
    }

    @Test
    fun `arabic font loader loads Noto Sans Arabic weights or returns valid PdfTypefaceSet roles`() {
        val loaded = PdfArabicFonts.loadOrNull(context)
        assertNotNull("Expected Noto Sans Arabic fonts to load from res/font/", loaded)
        loaded!!
        assertEquals(loaded.regular, loaded.forRole(isBold = false, textSizePt = 8.5f))
        assertEquals(loaded.semibold, loaded.forRole(isBold = true, textSizePt = 8.5f))
        assertEquals(loaded.semibold, loaded.forRole(isBold = true, textSizePt = 9.5f))
        assertEquals(loaded.bold, loaded.forRole(isBold = true, textSizePt = 12f))
        assertEquals(loaded.bold, loaded.forRole(isBold = true, textSizePt = 15f))
    }

    @Test
    fun `exportPdfReport with RTL provider and failing font loader falls back cleanly to full English PDF`() = runBlocking {
        seedSampleData()
        val drawnCalls = ArrayList<String>()
        val targetFactory = recordingTargetFactory(drawnCalls) { _, _, _ -> }

        val gatherer = ExportDataGatherer(
            diaryRepository = diaryRepository,
            foodsRepository = foodsRepository,
            workoutLogRepository = workoutLogRepository,
            exerciseRepository = exerciseRepository,
            appSettings = appSettings,
            referenceValuesRepository = referenceValuesRepository,
            nutrientTargetsRepository = nutrientTargetsRepository,
            clock = fixedClock,
            ioDispatcher = Dispatchers.Unconfined,
            observationTextResolver = AndroidPdfObservationTextResolver(context) { PdfLanguage.AR },
            pdfStringProvider = AndroidPdfStringProvider(context) { PdfLanguage.AR },
            englishObservationTextResolver = AndroidPdfObservationTextResolver(context) { PdfLanguage.EN },
            englishPdfStringProvider = AndroidPdfStringProvider(context) { PdfLanguage.EN },
            pdfFontLoader = { null } // Simulate missing/unreadable Noto Sans Arabic font
        )

        val out = ByteArrayOutputStream()
        val result = gatherer.export(
            request = PendingExportRequest(
                datasetType = ExportDatasetType.PRINTABLE_PDF_REPORT,
                resolvedRange = ExportDateRange(fixedToday.minusDays(2), fixedToday),
                includeEmptyDays = false,
                suggestedFileName = "fallback_report.pdf"
            ),
            outputStream = out,
            figureJsonLoader = { _, _ -> null },
            pdfTargetFactory = targetFactory
        )

        assertTrue(result.exportedRows >= 1)
        assertTrue(drawnCalls.contains("Fitness & Nutrition Report"))
        assertTrue(drawnCalls.contains("Summary"))
        assertTrue(drawnCalls.contains("Vitamin C"))
        assertFalse(drawnCalls.contains("تقرير اللياقة والتغذية"))
        assertFalse(drawnCalls.any { it.contains("فيتامين ج") })
    }

    @Test
    fun `exportPdfReport in Arabic mode mirrors table positions and footers while keeping figures LTR`() = runBlocking {
        seedSampleData()
        data class TextCall(val text: String, val x: Float, val alignRight: Boolean)
        val textCalls = ArrayList<TextCall>()
        val figureSidesAndX = ArrayList<Pair<FigureSide, Float>>()

        val targetFactory: () -> PdfDocumentTarget = {
            object : PdfDocumentTarget {
                override fun startPage(pageNumber: Int, widthPt: Int, heightPt: Int): PdfPageCanvas =
                    object : PdfPageCanvas {
                        override fun drawText(
                            text: String,
                            x: Float,
                            y: Float,
                            maxWidthPt: Float,
                            textSizePt: Float,
                            isBold: Boolean,
                            colorArgb: Int,
                            alignRight: Boolean
                        ) {
                            textCalls.add(TextCall(text, x, alignRight))
                        }
                        override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, strokeWidthPt: Float, colorArgb: Int) = Unit
                        override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, fillColorArgb: Int?, strokeColorArgb: Int?, strokeWidthPt: Float) = Unit
                        override fun drawBandLegendSwatch(left: Float, top: Float, sizePt: Float, band: VolumeBand) = Unit
                        override fun drawMuscleFigure(side: FigureSide, gender: FigureGender, bandByRegion: Map<MuscleRegion, VolumeBand>, left: Float, top: Float, widthPt: Float, heightPt: Float) {
                            figureSidesAndX.add(side to left)
                        }
                    }
                override fun finishPage(page: PdfPageCanvas) = Unit
                override fun writeTo(outputStream: OutputStream) {
                    outputStream.write("%PDF-1.4\n".toByteArray(Charsets.US_ASCII))
                }
                override fun close() = Unit
            }
        }

        val gatherer = ExportDataGatherer(
            diaryRepository = diaryRepository,
            foodsRepository = foodsRepository,
            workoutLogRepository = workoutLogRepository,
            exerciseRepository = exerciseRepository,
            appSettings = appSettings,
            referenceValuesRepository = referenceValuesRepository,
            nutrientTargetsRepository = nutrientTargetsRepository,
            clock = fixedClock,
            ioDispatcher = Dispatchers.Unconfined,
            observationTextResolver = AndroidPdfObservationTextResolver(context) { PdfLanguage.AR },
            pdfStringProvider = AndroidPdfStringProvider(context) { PdfLanguage.AR },
            englishObservationTextResolver = AndroidPdfObservationTextResolver(context) { PdfLanguage.EN },
            englishPdfStringProvider = AndroidPdfStringProvider(context) { PdfLanguage.EN },
            pdfFontLoader = { PdfArabicFonts.loadOrNull(context) }
        )

        gatherer.export(
            request = PendingExportRequest(
                datasetType = ExportDatasetType.PRINTABLE_PDF_REPORT,
                resolvedRange = ExportDateRange(fixedToday.minusDays(2), fixedToday),
                includeEmptyDays = false,
                suggestedFileName = "ar_report.pdf"
            ),
            outputStream = ByteArrayOutputStream(),
            figureJsonLoader = { _, _ -> null },
            pdfTargetFactory = targetFactory
        )

        // Arabic title & right-aligned headings
        val titleCall = textCalls.first { it.text == "تقرير اللياقة والتغذية" }
        assertTrue(titleCall.alignRight)

        // Page number mirrored to physical left in Arabic footer
        val pageNumCall = textCalls.first { it.text.startsWith("صفحة 1") }
        assertEquals(PdfPageSpec.CONTENT_LEFT_PT, pageNumCall.x, 0.01f)
        assertFalse(pageNumCall.alignRight)

        // Nutrient table mirrored: Flag column ("التنبيه") on the far left, Nutrient column ("المغذي") on the far right
        val flagHeader = textCalls.first { it.text == "التنبيه" }
        val nutrientHeader = textCalls.first { it.text == "المغذي" }
        assertTrue(flagHeader.x < nutrientHeader.x)
        assertFalse(flagHeader.alignRight)
        assertTrue(nutrientHeader.alignRight)

        // Arabic nutrient name, English exercise name, English muscle region
        assertTrue(textCalls.any { it.text.contains("فيتامين ج") })
        assertTrue(textCalls.any { it.text.contains("Barbell Bench Press") })
        assertTrue(textCalls.any { it.text.contains("Chest") })

        // Body figures stay LTR: FRONT left < BACK left
        val frontX = figureSidesAndX.first { it.first == FigureSide.FRONT }.second
        val backX = figureSidesAndX.first { it.first == FigureSide.BACK }.second
        assertTrue(frontX < backX)
    }

    private suspend fun seedSampleData() {
        val items = referenceValuesRepository.getNutrientCatalog()
        foodDb.foodDao().insertNutrients(
            items.map {
                NutrientEntity(it.key, it.name, it.unit, it.group, it.displayOrder, it.hasData, it.note)
            }
        )
        foodDb.foodDao().insertFoods(listOf(FoodEntity("f_c", "Orange", "Fruits", "CUSTOM")))
        foodDb.foodDao().insertFoodsFts(listOf(FoodFtsEntity(description = "Orange", foodId = "f_c")))
        foodDb.foodDao().insertFoodNutrients(
            listOf(
                FoodNutrientEntity("f_c", "energy_kcal", 50.0),
                FoodNutrientEntity("f_c", "vitamin_c_mg", 70.0)
            )
        )
        diaryRepository.insertEntry(
            DiaryEntryEntity(
                date = fixedToday.toEpochDay(),
                meal = MealType.BREAKFAST.name,
                foodId = "f_c",
                foodName = "Orange",
                grams = 100.0,
                servingLabel = "g",
                servingAmount = 100.0
            )
        )
        exerciseDb.exerciseDao().insertExercises(
            listOf(
                ExerciseRecordEntity(
                    key = "ex:bench",
                    source = "CUSTOM",
                    sourceId = "bench",
                    name = "Barbell Bench Press",
                    nameSearch = "barbell bench press",
                    equipment = "barbell",
                    equipmentRaw = "barbell",
                    category = "strength",
                    level = null,
                    bodyPart = "chest",
                    force = "push",
                    mechanic = "compound",
                    instructions = "[]",
                    mediaType = "NONE"
                )
            )
        )
        val exId = workoutLogRepository.addExerciseToDay(fixedToday.toEpochDay(), "ex:bench", "Barbell Bench Press")!!
        workoutLogRepository.addSet(exId, weightKg = 100.0, reps = 8, durationSeconds = null)
    }

    private fun recordingTargetFactory(
        drawnTexts: MutableList<String>,
        onDraw: (text: String, x: Float, alignRight: Boolean) -> Unit
    ): () -> PdfDocumentTarget = {
        object : PdfDocumentTarget {
            override fun startPage(pageNumber: Int, widthPt: Int, heightPt: Int): PdfPageCanvas =
                object : PdfPageCanvas {
                    override fun drawText(text: String, x: Float, y: Float, maxWidthPt: Float, textSizePt: Float, isBold: Boolean, colorArgb: Int, alignRight: Boolean) {
                        drawnTexts.add(text)
                        onDraw(text, x, alignRight)
                    }
                    override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, strokeWidthPt: Float, colorArgb: Int) = Unit
                    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, fillColorArgb: Int?, strokeColorArgb: Int?, strokeWidthPt: Float) = Unit
                    override fun drawBandLegendSwatch(left: Float, top: Float, sizePt: Float, band: VolumeBand) = Unit
                    override fun drawMuscleFigure(side: FigureSide, gender: FigureGender, bandByRegion: Map<MuscleRegion, VolumeBand>, left: Float, top: Float, widthPt: Float, heightPt: Float) = Unit
                }
            override fun finishPage(page: PdfPageCanvas) = Unit
            override fun writeTo(outputStream: OutputStream) {
                outputStream.write("%PDF-1.4\n".toByteArray(Charsets.US_ASCII))
            }
            override fun close() = Unit
        }
    }
}
