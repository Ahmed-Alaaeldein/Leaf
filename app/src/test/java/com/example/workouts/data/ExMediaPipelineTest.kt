package com.example.workouts.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExMediaPipelineTest {

    private class FakeAssetPackReader : AssetPackReader {
        val folders = mutableListOf<String>()
        val manifests = mutableMapOf<String, String>()
        val jsonlData = mutableMapOf<String, String>()
        val mediaFiles = mutableSetOf<String>()

        override fun listPackFolders(): List<String> = folders

        override fun readManifest(folder: String): String? = manifests[folder]

        override fun openExercisesStream(folder: String): InputStream? {
            val content = jsonlData[folder] ?: return null
            return ByteArrayInputStream(content.toByteArray(Charsets.UTF_8))
        }

        override fun mediaExists(folder: String, mediaFolder: String, fileName: String): Boolean {
            return mediaFiles.contains("$folder/$mediaFolder/$fileName")
        }
    }

    private class FakeExerciseDao : ExerciseDao {
        val packMeta = linkedMapOf<String, ExercisePackMetaEntity>()
        val exercises = linkedMapOf<String, ExerciseRecordEntity>()
        val muscles = mutableListOf<ExerciseMuscleEntity>()
        val media = mutableListOf<ExerciseMediaEntity>()
        var replaceCalls = 0

        override suspend fun getAllPackMeta(): List<ExercisePackMetaEntity> =
            packMeta.values.toList()

        override suspend fun getPackMeta(source: String): ExercisePackMetaEntity? =
            packMeta[source]

        override suspend fun insertPackMeta(meta: ExercisePackMetaEntity) {
            packMeta[meta.source] = meta
        }

        override suspend fun deletePackMeta(source: String) {
            packMeta.remove(source)
        }

        override suspend fun deleteExercisesBySource(source: String) {
            val removedKeys = exercises.values
                .filter { it.source == source }
                .map { it.key }
                .toSet()
            removedKeys.forEach { exercises.remove(it) }
            muscles.removeAll { it.exerciseKey in removedKeys }
            media.removeAll { it.exerciseKey in removedKeys }
        }

        override suspend fun insertExercises(exercises: List<ExerciseRecordEntity>) {
            exercises.forEach { this.exercises[it.key] = it }
        }

        override suspend fun insertMuscles(muscles: List<ExerciseMuscleEntity>) {
            this.muscles.addAll(muscles)
        }

        override suspend fun insertMedia(media: List<ExerciseMediaEntity>) {
            this.media.addAll(media)
        }

        override suspend fun replaceSourcePack(
            meta: ExercisePackMetaEntity,
            exercises: List<ExerciseRecordEntity>,
            muscles: List<ExerciseMuscleEntity>,
            media: List<ExerciseMediaEntity>
        ) {
            replaceCalls++
            super.replaceSourcePack(meta, exercises, muscles, media)
        }

        override suspend fun getExerciseByKey(key: String): ExerciseRecordEntity? = exercises[key]

        override suspend fun getExercisesByKeys(keys: List<String>): List<ExerciseRecordEntity> =
            keys.mapNotNull { exercises[it] }

        override suspend fun getMusclesForExercise(key: String): List<ExerciseMuscleEntity> =
            muscles.filter { it.exerciseKey == key }

        override suspend fun getMediaForExercise(key: String): List<ExerciseMediaEntity> =
            media.filter { it.exerciseKey == key }.sortedBy { it.position }

        override fun getExercisesFiltered(
            query: String,
            source: String,
            muscle: String,
            equipment: String,
            hasRegionFilter: Int,
            regionMuscles: List<String>,
            includeSecondary: Int
        ): Flow<List<ExerciseListItem>> = flowOf(emptyList())

        override suspend fun getSourceCountsList(): List<SourceFilterOption> = emptyList()
        override fun getSourceCounts(): Flow<List<SourceFilterOption>> = flowOf(emptyList())
        override fun getPrimaryMuscleCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override fun getEquipmentCounts(source: String): Flow<List<FilterOption>> = flowOf(emptyList())
        override suspend fun getExerciseCount(): Int = exercises.size
        override suspend fun getAllExerciseMuscles(): List<ExerciseMuscleEntity> = muscles.toList()
        override fun observeAllExerciseKeys(): Flow<List<String>> = flowOf(exercises.keys.sorted())
    }

    @Test
    fun mp4InGifPackImportsVideoAndMedia() = runBlocking {
        val dao = FakeExerciseDao()
        val reader = FakeAssetPackReader().apply {
            folders.add("gifset")
            manifests["gifset"] = """{"dataVersion":4,"sourceKey":"GIFSET","displayName":"3D Exercises","mediaType":"GIF","mediaFolder":"media"}"""
            mediaFiles.add("gifset/media/0001.mp4")
            jsonlData["gifset"] = """{"id":"0001","name":"Bench Press","target":"chest","equipment":"barbell","media":"0001.mp4"}"""
        }

        val reports = ExerciseImporter(dao, reader).importAllPacks()
        assertEquals(1, reports.size)
        assertEquals(1, reports[0].imported)
        assertEquals(0, reports[0].noMedia)

        val stored = dao.getExerciseByKey("GIFSET:0001")
        assertNotNull(stored)
        assertEquals("VIDEO", stored!!.mediaType)
        assertEquals(listOf("0001.mp4"), dao.getMediaForExercise("GIFSET:0001").map { it.file })
    }

    @Test
    fun missingMp4InGifPackSetsNoneAndCountsNoMedia() = runBlocking {
        val dao = FakeExerciseDao()
        val reader = FakeAssetPackReader().apply {
            folders.add("gifset")
            manifests["gifset"] = """{"dataVersion":4,"sourceKey":"GIFSET","displayName":"3D Exercises","mediaType":"GIF","mediaFolder":"media"}"""
            jsonlData["gifset"] = """{"id":"0002","name":"Missing Vid","target":"chest","media":"0002.mp4"}"""
        }

        val reports = ExerciseImporter(dao, reader).importAllPacks()
        assertEquals(1, reports.size)
        assertEquals(1, reports[0].imported)
        assertEquals(1, reports[0].noMedia)
        assertEquals("NONE", dao.getExerciseByKey("GIFSET:0002")?.mediaType)
        assertEquals(emptyList<ExerciseMediaEntity>(), dao.getMediaForExercise("GIFSET:0002"))
    }

    @Test
    fun bumpedDataVersionUpdatesDisplayNameTo3d() = runBlocking {
        val dao = FakeExerciseDao()
        val reader = FakeAssetPackReader().apply {
            folders.add("gifset")
            manifests["gifset"] = """{"dataVersion":3,"sourceKey":"GIFSET","displayName":"Exercise GIF set","mediaType":"GIF","mediaFolder":"media"}"""
            mediaFiles.add("gifset/media/0001.gif")
            jsonlData["gifset"] = """{"id":"0001","name":"Squat","target":"quads","media":"0001.gif"}"""
        }

        ExerciseImporter(dao, reader).importAllPacks()
        assertEquals("Exercise GIF set", dao.getPackMeta("GIFSET")?.displayName)
        assertEquals("GIF", dao.getExerciseByKey("GIFSET:0001")?.mediaType)

        reader.manifests["gifset"] = """{"dataVersion":4,"sourceKey":"GIFSET","displayName":"3D Exercises","mediaType":"GIF","mediaFolder":"media"}"""
        reader.mediaFiles.clear()
        reader.mediaFiles.add("gifset/media/0001.mp4")
        reader.jsonlData["gifset"] = """{"id":"0001","name":"Squat","target":"quads","media":"0001.mp4"}"""

        val v4Reports = ExerciseImporter(dao, reader).importAllPacks()
        assertEquals(1, v4Reports.size)
        assertEquals(4, dao.getPackMeta("GIFSET")?.dataVersion)
        assertEquals("3D Exercises", dao.getPackMeta("GIFSET")?.displayName)
        assertEquals("VIDEO", dao.getExerciseByKey("GIFSET:0001")?.mediaType)
        assertEquals(listOf("0001.mp4"), dao.getMediaForExercise("GIFSET:0001").map { it.file })
    }

    @Test
    fun sameDataVersionSkipsReimportCleanly() = runBlocking {
        val dao = FakeExerciseDao()
        val reader = FakeAssetPackReader().apply {
            folders.add("gifset")
            manifests["gifset"] = """{"dataVersion":4,"sourceKey":"GIFSET","displayName":"3D Exercises","mediaType":"GIF","mediaFolder":"media"}"""
            mediaFiles.add("gifset/media/0001.mp4")
            jsonlData["gifset"] = """{"id":"0001","name":"Squat","target":"quads","media":"0001.mp4"}"""
        }

        val first = ExerciseImporter(dao, reader).importAllPacks()
        assertEquals(1, first.size)
        assertEquals(1, dao.replaceCalls)

        val second = ExerciseImporter(dao, reader).importAllPacks()
        assertEquals(0, second.size)
        assertEquals(1, dao.replaceCalls)
    }

    @Test
    fun photosPackIgnoresMp4ExtensionRule() = runBlocking {
        val dao = FakeExerciseDao()
        val reader = FakeAssetPackReader().apply {
            folders.add("photoset")
            manifests["photoset"] = """{"dataVersion":2,"sourceKey":"PHOTOSET","displayName":"Real Life Exercises","mediaType":"PHOTOS","mediaFolder":"images"}"""
            mediaFiles.addAll(listOf("photoset/images/0.mp4", "photoset/images/1.webp"))
            jsonlData["photoset"] = """{"id":"Sit_Up","name":"Sit Up","primary":["abdominals"],"images":["0.mp4","1.webp"]}"""
        }

        val reports = ExerciseImporter(dao, reader).importAllPacks()
        assertEquals(1, reports.size)
        assertEquals(0, reports[0].noMedia)
        assertEquals("PHOTOS", dao.getExerciseByKey("PHOTOSET:Sit_Up")?.mediaType)
        assertEquals(
            listOf("0.mp4", "1.webp"),
            dao.getMediaForExercise("PHOTOSET:Sit_Up").map { it.file }
        )
    }
}
