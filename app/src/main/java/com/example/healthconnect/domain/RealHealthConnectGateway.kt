package com.example.healthconnect.domain

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.activityextras.domain.ActivityExtraMetric
import com.example.activityextras.domain.EXERCISE_SESSIONS_PAGE_SIZE
import com.example.activityextras.domain.ExerciseTypeCategory
import com.example.activityextras.domain.MAX_RAW_EXERCISE_RECORDS_PER_DAY
import com.example.activityextras.domain.RawActivityExtrasSnapshot
import com.example.activityextras.domain.RawExerciseSession
import com.example.bodymeasurements.domain.BodyMeasurementMetricType
import com.example.bodymeasurements.domain.RawBodyMeasurementSnapshot
import com.example.healthconnect.hydration.domain.HYDRATION_WRITE_BATCH_SIZE
import com.example.healthconnect.hydration.domain.HydrationBatchOutcome
import com.example.healthconnect.hydration.domain.HydrationDeleteResult
import com.example.healthconnect.hydration.domain.HydrationRecordHealthConnectAdapter
import com.example.healthconnect.hydration.domain.HydrationWriteResult
import com.example.healthconnect.hydration.domain.MappedHydrationRecord
import com.example.healthconnect.nutrition.domain.MappedNutritionRecord
import com.example.healthconnect.nutrition.domain.NUTRITION_WRITE_BATCH_SIZE
import com.example.healthconnect.nutrition.domain.NutritionBatchOutcome
import com.example.healthconnect.nutrition.domain.NutritionDeleteResult
import com.example.healthconnect.nutrition.domain.NutritionRecordHealthConnectAdapter
import com.example.healthconnect.nutrition.domain.NutritionWriteResult
import com.example.vitals.domain.MAX_VITALS_SAMPLES_PER_DAY
import com.example.vitals.domain.RawBloodPressureSample
import com.example.vitals.domain.RawHeartRateAggregate
import com.example.vitals.domain.RawHeartRateSample
import com.example.vitals.domain.RawScalarSample
import com.example.vitals.domain.RawSleepSession
import com.example.vitals.domain.RawSleepStage
import com.example.vitals.domain.RawVitalsSnapshot
import com.example.vitals.domain.SleepStageType
import com.example.vitals.domain.VitalsMetricType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant

class RealHealthConnectGateway(
    private val context: Context,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : HealthConnectGateway {

    override fun stepsPermission(): String =
        HealthPermission.getReadPermission(StepsRecord::class)

    override fun activeCaloriesPermission(): String =
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)

    override fun vitalsPermissionsMap(): Map<VitalsMetricType, String> = mapOf(
        VitalsMetricType.SLEEP to HealthPermission.getReadPermission(SleepSessionRecord::class),
        VitalsMetricType.HEART_RATE to HealthPermission.getReadPermission(HeartRateRecord::class),
        VitalsMetricType.RESTING_HEART_RATE to HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        VitalsMetricType.HRV to HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        VitalsMetricType.OXYGEN_SATURATION to HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        VitalsMetricType.RESPIRATORY_RATE to HealthPermission.getReadPermission(RespiratoryRateRecord::class),
        VitalsMetricType.BODY_TEMPERATURE to HealthPermission.getReadPermission(BodyTemperatureRecord::class),
        VitalsMetricType.BLOOD_PRESSURE to HealthPermission.getReadPermission(BloodPressureRecord::class),
        VitalsMetricType.BLOOD_GLUCOSE to HealthPermission.getReadPermission(BloodGlucoseRecord::class)
    )

    override fun distancePermission(): String =
        HealthPermission.getReadPermission(DistanceRecord::class)

    override fun exercisePermission(): String =
        HealthPermission.getReadPermission(ExerciseSessionRecord::class)

    override fun totalCaloriesPermission(): String =
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)

    override fun activityExtrasPermissionsMap(): Map<ActivityExtraMetric, String> = mapOf(
        ActivityExtraMetric.DISTANCE to distancePermission(),
        ActivityExtraMetric.EXERCISE to exercisePermission(),
        ActivityExtraMetric.TOTAL_CALORIES to totalCaloriesPermission()
    )

    override fun bodyMeasurementPermissionsMap(): Map<BodyMeasurementMetricType, String> = mapOf(
        BodyMeasurementMetricType.WEIGHT to HealthPermission.getReadPermission(WeightRecord::class),
        BodyMeasurementMetricType.HEIGHT to HealthPermission.getReadPermission(HeightRecord::class),
        BodyMeasurementMetricType.BODY_FAT to HealthPermission.getReadPermission(BodyFatRecord::class),
        BodyMeasurementMetricType.LEAN_BODY_MASS to HealthPermission.getReadPermission(LeanBodyMassRecord::class),
        BodyMeasurementMetricType.BONE_MASS to HealthPermission.getReadPermission(BoneMassRecord::class),
        BodyMeasurementMetricType.BODY_WATER_MASS to HealthPermission.getReadPermission(BodyWaterMassRecord::class),
        BodyMeasurementMetricType.BASAL_METABOLIC_RATE to HealthPermission.getReadPermission(BasalMetabolicRateRecord::class)
    )

    override fun createPermissionRequestContract(): ActivityResultContract<Set<String>, Set<String>> =
        PermissionController.createRequestPermissionResultContract()

    override fun createHealthConnectSettingsIntent(): Intent =
        Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)

    override suspend fun getAvailability(): HealthConnectAvailability = withContext(ioDispatcher) {
        when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    override suspend fun getGrantedPermissions(): Set<String> = withContext(ioDispatcher) {
        val client = HealthConnectClient.getOrCreate(context)
        client.permissionController.getGrantedPermissions()
    }

    override suspend fun readTodayTotals(
        startTime: Instant,
        endTime: Instant
    ): HealthConnectTodayTotals = withContext(ioDispatcher) {
        if (!endTime.isAfter(startTime)) {
            return@withContext HealthConnectTodayTotals(
                steps = null,
                activeCaloriesKcal = null,
                dataOrigins = emptyList(),
                readTimestamp = clock.instant()
            )
        }
        val client = HealthConnectClient.getOrCreate(context)
        val request = AggregateRequest(
            metrics = setOf(
                StepsRecord.COUNT_TOTAL,
                ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL
            ),
            timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
        )
        val result = client.aggregate(request)
        val steps: Long? = result[StepsRecord.COUNT_TOTAL]
        val activeCaloriesKcal: Double? =
            result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
        val origins = result.dataOrigins
            .map { it.packageName }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
        HealthConnectTodayTotals(
            steps = steps,
            activeCaloriesKcal = activeCaloriesKcal,
            dataOrigins = origins,
            readTimestamp = clock.instant()
        )
    }

    override suspend fun readActiveCaloriesKcal(
        startTime: Instant,
        endTime: Instant
    ): Double? = withContext(ioDispatcher) {
        if (!endTime.isAfter(startTime)) {
            return@withContext null
        }
        val client = HealthConnectClient.getOrCreate(context)
        val request = AggregateRequest(
            metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
            timeRangeFilter = TimeRangeFilter.between(startTime, endTime)
        )
        val result = client.aggregate(request)
        result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
    }

    override suspend fun readSleepAndVitals(
        dayStart: Instant,
        windowEnd: Instant,
        sleepSearchStart: Instant,
        grantedPermissions: Set<String>
    ): RawVitalsSnapshot? = withContext(ioDispatcher) {
        if (!windowEnd.isAfter(dayStart)) {
            return@withContext RawVitalsSnapshot(grantedMetrics = emptySet())
        }
        val permMap = vitalsPermissionsMap()
        val requestedMetrics = permMap
            .filterValues { it in grantedPermissions }
            .keys
        if (requestedMetrics.isEmpty()) {
            return@withContext RawVitalsSnapshot(grantedMetrics = emptySet())
        }

        val client = HealthConnectClient.getOrCreate(context)
        val dayFilter = TimeRangeFilter.between(dayStart, windowEnd)
        val sleepFilter = TimeRangeFilter.between(sleepSearchStart, windowEnd)
        val failedMetrics = mutableSetOf<VitalsMetricType>()

        val sleepSessions = if (VitalsMetricType.SLEEP in requestedMetrics) {
            runMetricRead(VitalsMetricType.SLEEP, failedMetrics) {
                readPaginatedNewestFirst<SleepSessionRecord>(client, sleepFilter).records.map { record ->
                    RawSleepSession(
                        startTime = record.startTime,
                        endTime = record.endTime,
                        sourcePackage = record.metadata.dataOrigin.packageName,
                        stages = record.stages.map { stage ->
                            RawSleepStage(
                                startTime = stage.startTime,
                                endTime = stage.endTime,
                                stage = mapSleepStage(stage.stage)
                            )
                        }
                    )
                }
            } ?: emptyList()
        } else emptyList()

        var heartRateAggregate: RawHeartRateAggregate? = null
        var heartRateTruncated = false
        val heartRateSamples = if (VitalsMetricType.HEART_RATE in requestedMetrics) {
            runMetricRead(VitalsMetricType.HEART_RATE, failedMetrics) {
                heartRateAggregate = try {
                    val agg = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(
                                HeartRateRecord.BPM_MIN,
                                HeartRateRecord.BPM_MAX,
                                HeartRateRecord.BPM_AVG,
                                HeartRateRecord.MEASUREMENTS_COUNT
                            ),
                            timeRangeFilter = dayFilter
                        )
                    )
                    RawHeartRateAggregate(
                        minBpm = agg[HeartRateRecord.BPM_MIN],
                        maxBpm = agg[HeartRateRecord.BPM_MAX],
                        avgBpm = agg[HeartRateRecord.BPM_AVG],
                        count = agg[HeartRateRecord.MEASUREMENTS_COUNT]
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                val collected = mutableListOf<RawHeartRateSample>()
                var token: String? = null
                do {
                    val response = client.readRecords(
                        ReadRecordsRequest(
                            recordType = HeartRateRecord::class,
                            timeRangeFilter = dayFilter,
                            ascendingOrder = false,
                            pageSize = PAGE_SIZE,
                            pageToken = token
                        )
                    )
                    for (record in response.records) {
                        val origin = record.metadata.dataOrigin.packageName
                        val sortedRecordSamples = record.samples.sortedByDescending { it.time }
                        for (sample in sortedRecordSamples) {
                            collected.add(
                                RawHeartRateSample(
                                    time = sample.time,
                                    beatsPerMinute = sample.beatsPerMinute,
                                    sourcePackage = origin
                                )
                            )
                        }
                    }
                    token = response.pageToken
                    if (collected.size >= MAX_VITALS_SAMPLES_PER_DAY) {
                        if (token != null || collected.size > MAX_VITALS_SAMPLES_PER_DAY) {
                            heartRateTruncated = true
                        }
                        break
                    }
                } while (token != null)
                collected
                    .sortedByDescending { it.time }
                    .take(MAX_VITALS_SAMPLES_PER_DAY)
            } ?: emptyList()
        } else emptyList()

        val restingHr = if (VitalsMetricType.RESTING_HEART_RATE in requestedMetrics) {
            runMetricRead(VitalsMetricType.RESTING_HEART_RATE, failedMetrics) {
                readPaginatedNewestFirst<RestingHeartRateRecord>(client, dayFilter).records.map {
                    RawScalarSample(
                        time = it.time,
                        value = it.beatsPerMinute.toDouble(),
                        sourcePackage = it.metadata.dataOrigin.packageName
                    )
                }
            } ?: emptyList()
        } else emptyList()

        val hrv = if (VitalsMetricType.HRV in requestedMetrics) {
            runMetricRead(VitalsMetricType.HRV, failedMetrics) {
                readPaginatedNewestFirst<HeartRateVariabilityRmssdRecord>(client, dayFilter).records.map {
                    RawScalarSample(
                        time = it.time,
                        value = it.heartRateVariabilityMillis,
                        sourcePackage = it.metadata.dataOrigin.packageName
                    )
                }
            } ?: emptyList()
        } else emptyList()

        val spo2 = if (VitalsMetricType.OXYGEN_SATURATION in requestedMetrics) {
            runMetricRead(VitalsMetricType.OXYGEN_SATURATION, failedMetrics) {
                readPaginatedNewestFirst<OxygenSaturationRecord>(client, dayFilter).records.map {
                    RawScalarSample(
                        time = it.time,
                        value = it.percentage.value,
                        sourcePackage = it.metadata.dataOrigin.packageName
                    )
                }
            } ?: emptyList()
        } else emptyList()

        val respRate = if (VitalsMetricType.RESPIRATORY_RATE in requestedMetrics) {
            runMetricRead(VitalsMetricType.RESPIRATORY_RATE, failedMetrics) {
                readPaginatedNewestFirst<RespiratoryRateRecord>(client, dayFilter).records.map {
                    RawScalarSample(
                        time = it.time,
                        value = it.rate,
                        sourcePackage = it.metadata.dataOrigin.packageName
                    )
                }
            } ?: emptyList()
        } else emptyList()

        val temp = if (VitalsMetricType.BODY_TEMPERATURE in requestedMetrics) {
            runMetricRead(VitalsMetricType.BODY_TEMPERATURE, failedMetrics) {
                readPaginatedNewestFirst<BodyTemperatureRecord>(client, dayFilter).records.map {
                    RawScalarSample(
                        time = it.time,
                        value = it.temperature.inCelsius,
                        sourcePackage = it.metadata.dataOrigin.packageName
                    )
                }
            } ?: emptyList()
        } else emptyList()

        val bp = if (VitalsMetricType.BLOOD_PRESSURE in requestedMetrics) {
            runMetricRead(VitalsMetricType.BLOOD_PRESSURE, failedMetrics) {
                readPaginatedNewestFirst<BloodPressureRecord>(client, dayFilter).records.map {
                    RawBloodPressureSample(
                        time = it.time,
                        systolicMmHg = it.systolic.inMillimetersOfMercury,
                        diastolicMmHg = it.diastolic.inMillimetersOfMercury,
                        sourcePackage = it.metadata.dataOrigin.packageName
                    )
                }
            } ?: emptyList()
        } else emptyList()

        val glucose = if (VitalsMetricType.BLOOD_GLUCOSE in requestedMetrics) {
            runMetricRead(VitalsMetricType.BLOOD_GLUCOSE, failedMetrics) {
                readPaginatedNewestFirst<BloodGlucoseRecord>(client, dayFilter).records.map {
                    RawScalarSample(
                        time = it.time,
                        value = it.level.inMilligramsPerDeciliter,
                        sourcePackage = it.metadata.dataOrigin.packageName
                    )
                }
            } ?: emptyList()
        } else emptyList()

        RawVitalsSnapshot(
            grantedMetrics = requestedMetrics - failedMetrics,
            sleepSessions = sleepSessions,
            heartRateSamples = heartRateSamples,
            heartRateAggregate = heartRateAggregate,
            heartRateSamplesTruncated = heartRateTruncated,
            restingHeartRateSamples = restingHr,
            hrvSamples = hrv,
            oxygenSaturationSamples = spo2,
            respiratoryRateSamples = respRate,
            bodyTemperatureCelsiusSamples = temp,
            bloodPressureSamples = bp,
            bloodGlucoseMgDlSamples = glucose,
            failedMetrics = failedMetrics.toSet()
        )
    }

    private data class PaginatedResult<T : Record>(
        val records: List<T>,
        val truncated: Boolean
    )

    private suspend inline fun <reified T : Record> readPaginatedNewestFirst(
        client: HealthConnectClient,
        filter: TimeRangeFilter
    ): PaginatedResult<T> {
        val collected = mutableListOf<T>()
        var token: String? = null
        var truncated = false
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = T::class,
                    timeRangeFilter = filter,
                    ascendingOrder = false,
                    pageSize = PAGE_SIZE,
                    pageToken = token
                )
            )
            collected.addAll(response.records)
            token = response.pageToken
            if (collected.size >= MAX_VITALS_SAMPLES_PER_DAY) {
                if (token != null || collected.size > MAX_VITALS_SAMPLES_PER_DAY) {
                    truncated = true
                }
                break
            }
        } while (token != null)
        return PaginatedResult(
            records = collected.take(MAX_VITALS_SAMPLES_PER_DAY),
            truncated = truncated
        )
    }

    private suspend inline fun <T> runMetricRead(
        metric: VitalsMetricType,
        failedMetrics: MutableSet<VitalsMetricType>,
        crossinline block: suspend () -> T
    ): T? {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failedMetrics.add(metric)
            null
        }
    }

    private fun mapSleepStage(stage: Int): SleepStageType = when (stage) {
        SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStageType.LIGHT
        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
        SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStageType.SLEEPING
        SleepSessionRecord.STAGE_TYPE_AWAKE -> SleepStageType.AWAKE
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> SleepStageType.AWAKE_IN_BED
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageType.OUT_OF_BED
        else -> SleepStageType.UNKNOWN
    }

    override suspend fun readActivityExtras(
        dayStart: Instant,
        windowEnd: Instant,
        grantedPermissions: Set<String>
    ): RawActivityExtrasSnapshot? = withContext(ioDispatcher) {
        if (!windowEnd.isAfter(dayStart)) {
            return@withContext RawActivityExtrasSnapshot(grantedMetrics = emptySet())
        }
        val permMap = activityExtrasPermissionsMap()
        val requestedMetrics = permMap
            .filterValues { it in grantedPermissions }
            .keys
        if (requestedMetrics.isEmpty()) {
            return@withContext RawActivityExtrasSnapshot(grantedMetrics = emptySet())
        }

        val client = HealthConnectClient.getOrCreate(context)
        val dayFilter = TimeRangeFilter.between(dayStart, windowEnd)
        val failedMetrics = mutableSetOf<ActivityExtraMetric>()
        val revokedMetrics = mutableSetOf<ActivityExtraMetric>()

        var distanceMeters: Double? = null
        var distanceOrigins: List<String> = emptyList()
        if (ActivityExtraMetric.DISTANCE in requestedMetrics) {
            runActivityMetricRead(ActivityExtraMetric.DISTANCE, failedMetrics, revokedMetrics) {
                val result = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                        timeRangeFilter = dayFilter
                    )
                )
                distanceMeters = result[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                distanceOrigins = result.dataOrigins
                    .map { it.packageName }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted()
            }
        }

        var exerciseTruncated = false
        val exerciseSessions = if (ActivityExtraMetric.EXERCISE in requestedMetrics) {
            runActivityMetricRead(ActivityExtraMetric.EXERCISE, failedMetrics, revokedMetrics) {
                val collected = mutableListOf<RawExerciseSession>()
                var token: String? = null
                do {
                    val response = client.readRecords(
                        ReadRecordsRequest(
                            recordType = ExerciseSessionRecord::class,
                            timeRangeFilter = dayFilter,
                            ascendingOrder = true,
                            pageSize = EXERCISE_SESSIONS_PAGE_SIZE,
                            pageToken = token
                        )
                    )
                    for (record in response.records) {
                        collected.add(
                            RawExerciseSession(
                                startTime = record.startTime,
                                endTime = record.endTime,
                                category = mapExerciseTypeCategory(record.exerciseType),
                                title = record.title,
                                sourcePackage = record.metadata.dataOrigin.packageName
                            )
                        )
                    }
                    token = response.pageToken
                    if (collected.size >= MAX_RAW_EXERCISE_RECORDS_PER_DAY) {
                        if (token != null || collected.size > MAX_RAW_EXERCISE_RECORDS_PER_DAY) {
                            exerciseTruncated = true
                        }
                        break
                    }
                } while (token != null)
                collected.take(MAX_RAW_EXERCISE_RECORDS_PER_DAY)
            } ?: emptyList()
        } else emptyList()

        var totalCaloriesKcal: Double? = null
        var totalCaloriesOrigins: List<String> = emptyList()
        if (ActivityExtraMetric.TOTAL_CALORIES in requestedMetrics) {
            runActivityMetricRead(ActivityExtraMetric.TOTAL_CALORIES, failedMetrics, revokedMetrics) {
                val result = client.aggregate(
                    AggregateRequest(
                        metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                        timeRangeFilter = dayFilter
                    )
                )
                totalCaloriesKcal = result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                totalCaloriesOrigins = result.dataOrigins
                    .map { it.packageName }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted()
            }
        }

        RawActivityExtrasSnapshot(
            grantedMetrics = requestedMetrics - failedMetrics - revokedMetrics,
            distanceMeters = distanceMeters,
            distanceOrigins = distanceOrigins,
            exerciseSessions = exerciseSessions,
            exerciseSessionsTruncated = exerciseTruncated,
            totalCaloriesKcal = totalCaloriesKcal,
            totalCaloriesOrigins = totalCaloriesOrigins,
            failedMetrics = failedMetrics.toSet(),
            revokedMetrics = revokedMetrics.toSet()
        )
    }

    override suspend fun readBodyMeasurements(
        startTime: Instant,
        endTime: Instant,
        grantedPermissions: Set<String>
    ): RawBodyMeasurementSnapshot = withContext(ioDispatcher) {
        if (!endTime.isAfter(startTime)) {
            return@withContext RawBodyMeasurementSnapshot()
        }
        val requestedMetrics = bodyMeasurementPermissionsMap()
            .filterValues { it in grantedPermissions }
            .keys
        if (requestedMetrics.isEmpty()) {
            return@withContext RawBodyMeasurementSnapshot()
        }
        val client = HealthConnectClient.getOrCreate(context)
        RealHealthConnectBodyMeasurementsReader.read(
            client = client,
            startTime = startTime,
            endTime = endTime,
            grantedMetrics = requestedMetrics
        )
    }

    override fun nutritionWritePermission(): String =
        HealthPermission.getWritePermission(NutritionRecord::class)

    override suspend fun hasNutritionWritePermission(): Boolean = withContext(ioDispatcher) {
        try {
            if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
                return@withContext false
            }
            val client = HealthConnectClient.getOrCreate(context)
            nutritionWritePermission() in client.permissionController.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun writeNutritionRecords(
        records: List<MappedNutritionRecord>,
        versions: Map<Long, Long>
    ): NutritionWriteResult = withContext(ioDispatcher) {
        if (records.isEmpty()) {
            return@withContext NutritionWriteResult.Completed(emptyList())
        }
        val client = getAvailableClientOrNull()
            ?: return@withContext NutritionWriteResult.Unavailable

        val outcomes = ArrayList<NutritionBatchOutcome<MappedNutritionRecord>>()
        for (batch in records.chunked(NUTRITION_WRITE_BATCH_SIZE)) {
            val hcRecords = batch.map { mapped ->
                val versionMs = versions[mapped.entryId]
                    ?: error("Missing clientRecordVersion for entryId=${mapped.entryId}")
                NutritionRecordHealthConnectAdapter.toHealthConnectRecord(
                    mapped = mapped,
                    clientRecordVersionMs = versionMs
                )
            }
            try {
                client.insertRecords(hcRecords)
                outcomes.add(NutritionBatchOutcome(items = batch, error = null))
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                return@withContext NutritionWriteResult.PermissionRevoked(
                    completedBatches = outcomes.toList()
                )
            } catch (e: Exception) {
                outcomes.add(NutritionBatchOutcome(items = batch, error = e))
            }
        }
        NutritionWriteResult.Completed(outcomes)
    }

    override suspend fun deleteNutritionByClientIds(
        clientRecordIds: List<String>
    ): NutritionDeleteResult = withContext(ioDispatcher) {
        if (clientRecordIds.isEmpty()) {
            return@withContext NutritionDeleteResult.Completed(emptyList())
        }
        val client = getAvailableClientOrNull()
            ?: return@withContext NutritionDeleteResult.Unavailable

        val outcomes = ArrayList<NutritionBatchOutcome<String>>()
        for (batch in clientRecordIds.chunked(NUTRITION_WRITE_BATCH_SIZE)) {
            try {
                client.deleteRecords(
                    recordType = NutritionRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = batch
                )
                outcomes.add(NutritionBatchOutcome(items = batch, error = null))
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                return@withContext NutritionDeleteResult.PermissionRevoked(
                    completedBatches = outcomes.toList()
                )
            } catch (e: Exception) {
                outcomes.add(NutritionBatchOutcome(items = batch, error = e))
            }
        }
        NutritionDeleteResult.Completed(outcomes)
    }

    override suspend fun deleteAllOwnNutritionRecords(): NutritionDeleteResult =
        withContext(ioDispatcher) {
            val client = getAvailableClientOrNull()
                ?: return@withContext NutritionDeleteResult.Unavailable

            try {
                val endTime = clock.instant().plusSeconds(ALL_TIME_FUTURE_SECONDS)
                client.deleteRecords(
                    recordType = NutritionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(Instant.EPOCH, endTime)
                )
                NutritionDeleteResult.Completed(emptyList())
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                NutritionDeleteResult.PermissionRevoked()
            } catch (e: Exception) {
                NutritionDeleteResult.Completed(
                    listOf(NutritionBatchOutcome(items = emptyList(), error = e))
                )
            }
        }

    override fun hydrationWritePermission(): String =
        HealthPermission.getWritePermission(HydrationRecord::class)

    override suspend fun hasHydrationWritePermission(): Boolean = withContext(ioDispatcher) {
        try {
            if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
                return@withContext false
            }
            val client = HealthConnectClient.getOrCreate(context)
            hydrationWritePermission() in client.permissionController.getGrantedPermissions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun writeHydrationRecords(
        records: List<MappedHydrationRecord>,
        versions: Map<Long, Long>
    ): HydrationWriteResult = withContext(ioDispatcher) {
        if (records.isEmpty()) {
            return@withContext HydrationWriteResult.Completed(emptyList())
        }
        val client = getAvailableClientOrNull()
            ?: return@withContext HydrationWriteResult.Unavailable

        val outcomes = ArrayList<HydrationBatchOutcome<MappedHydrationRecord>>()
        for (batch in records.chunked(HYDRATION_WRITE_BATCH_SIZE)) {
            val hcRecords = batch.map { mapped ->
                val versionMs = versions[mapped.entryId]
                    ?: error("Missing clientRecordVersion for entryId=${mapped.entryId}")
                HydrationRecordHealthConnectAdapter.toHealthConnectRecord(
                    mapped = mapped,
                    clientRecordVersionMs = versionMs
                )
            }
            try {
                client.insertRecords(hcRecords)
                outcomes.add(HydrationBatchOutcome(items = batch, error = null))
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                return@withContext HydrationWriteResult.PermissionRevoked(
                    completedBatches = outcomes.toList()
                )
            } catch (e: Exception) {
                outcomes.add(HydrationBatchOutcome(items = batch, error = e))
            }
        }
        HydrationWriteResult.Completed(outcomes)
    }

    override suspend fun deleteHydrationByClientIds(
        clientRecordIds: List<String>
    ): HydrationDeleteResult = withContext(ioDispatcher) {
        if (clientRecordIds.isEmpty()) {
            return@withContext HydrationDeleteResult.Completed(emptyList())
        }
        val client = getAvailableClientOrNull()
            ?: return@withContext HydrationDeleteResult.Unavailable

        val outcomes = ArrayList<HydrationBatchOutcome<String>>()
        for (batch in clientRecordIds.chunked(HYDRATION_WRITE_BATCH_SIZE)) {
            try {
                client.deleteRecords(
                    recordType = HydrationRecord::class,
                    recordIdsList = emptyList(),
                    clientRecordIdsList = batch
                )
                outcomes.add(HydrationBatchOutcome(items = batch, error = null))
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                return@withContext HydrationDeleteResult.PermissionRevoked(
                    completedBatches = outcomes.toList()
                )
            } catch (e: Exception) {
                outcomes.add(HydrationBatchOutcome(items = batch, error = e))
            }
        }
        HydrationDeleteResult.Completed(outcomes)
    }

    override suspend fun deleteAllOwnHydrationRecords(): HydrationDeleteResult =
        withContext(ioDispatcher) {
            val client = getAvailableClientOrNull()
                ?: return@withContext HydrationDeleteResult.Unavailable

            try {
                val endTime = clock.instant().plusSeconds(ALL_TIME_FUTURE_SECONDS)
                client.deleteRecords(
                    recordType = HydrationRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(Instant.EPOCH, endTime)
                )
                HydrationDeleteResult.Completed(emptyList())
            } catch (e: CancellationException) {
                throw e
            } catch (_: SecurityException) {
                HydrationDeleteResult.PermissionRevoked()
            } catch (e: Exception) {
                HydrationDeleteResult.Completed(
                    listOf(HydrationBatchOutcome(items = emptyList(), error = e))
                )
            }
        }

    private fun getAvailableClientOrNull(): HealthConnectClient? {
        return try {
            if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
                null
            } else {
                HealthConnectClient.getOrCreate(context)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend inline fun <T> runActivityMetricRead(
        metric: ActivityExtraMetric,
        failedMetrics: MutableSet<ActivityExtraMetric>,
        revokedMetrics: MutableSet<ActivityExtraMetric>,
        crossinline block: suspend () -> T
    ): T? {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            revokedMetrics.add(metric)
            null
        } catch (_: Exception) {
            failedMetrics.add(metric)
            null
        }
    }

    private fun mapExerciseTypeCategory(exerciseType: Int): ExerciseTypeCategory = when (exerciseType) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> ExerciseTypeCategory.WALKING
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> ExerciseTypeCategory.RUNNING
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> ExerciseTypeCategory.BIKING
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> ExerciseTypeCategory.STRENGTH_TRAINING
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> ExerciseTypeCategory.HIIT
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> ExerciseTypeCategory.SWIMMING
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> ExerciseTypeCategory.YOGA
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> ExerciseTypeCategory.HIKING
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> ExerciseTypeCategory.ROWING
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> ExerciseTypeCategory.ELLIPTICAL
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> ExerciseTypeCategory.STAIR_CLIMBING
        ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> ExerciseTypeCategory.DANCING
        ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> ExerciseTypeCategory.PILATES
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> ExerciseTypeCategory.STRETCHING
        ExerciseSessionRecord.EXERCISE_TYPE_SOCCER,
        ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AMERICAN,
        ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AUSTRALIAN -> ExerciseTypeCategory.FOOTBALL_OR_SOCCER
        else -> ExerciseTypeCategory.OTHER
    }

    companion object {
        private const val PAGE_SIZE = 1000
        private const val ALL_TIME_FUTURE_SECONDS = 36_500L * 86_400L
    }
}
