package com.rudnam.app.feature.wakeping.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.rudnam.app.feature.wakeping.domain.AutoWalkSummary
import com.rudnam.app.feature.wakeping.domain.DedicatedWorkoutEntry
import com.rudnam.app.feature.wakeping.domain.MovementTelemetry
import com.rudnam.app.feature.wakeping.domain.RawExerciseSession
import com.rudnam.app.feature.wakeping.domain.RawSleepSession
import com.rudnam.app.feature.wakeping.domain.SleepConsistencyCalculator
import com.rudnam.app.feature.wakeping.domain.SleepStageCategory
import com.rudnam.app.feature.wakeping.domain.SleepTelemetry
import com.rudnam.app.feature.wakeping.domain.WakeUpTelemetry
import com.rudnam.app.feature.wakeping.domain.WorkoutProcessor
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import kotlin.math.roundToInt

sealed interface HealthConnectStatus {
    data object AvailableAllGranted : HealthConnectStatus
    data class AvailablePartiallyGranted(
        val grantedCount: Int,
        val totalCount: Int
    ) : HealthConnectStatus
    data object AvailableNotGranted : HealthConnectStatus
    data object NotInstalled : HealthConnectStatus
    data object NotSupported : HealthConnectStatus
}

class HealthConnectSleepReader(context: Context) {

    private val appContext = context.applicationContext

    val sleepReadPermission: String = HealthPermission.getReadPermission(SleepSessionRecord::class)
    val exerciseReadPermission: String = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    val activeCaloriesReadPermission: String = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
    val totalCaloriesReadPermission: String = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
    val stepsReadPermission: String = HealthPermission.getReadPermission(StepsRecord::class)
    val distanceReadPermission: String = HealthPermission.getReadPermission(DistanceRecord::class)
    val restingHeartRateReadPermission: String = HealthPermission.getReadPermission(RestingHeartRateRecord::class)
    val heartRateReadPermission: String = HealthPermission.getReadPermission(HeartRateRecord::class)

    val requiredPermissions: Set<String> = setOf(
        sleepReadPermission,
        exerciseReadPermission,
        activeCaloriesReadPermission,
        totalCaloriesReadPermission,
        stepsReadPermission,
        distanceReadPermission,
        restingHeartRateReadPermission,
        heartRateReadPermission
    )

    suspend fun getStatus(): HealthConnectStatus {
        return when (HealthConnectClient.getSdkStatus(appContext)) {
            HealthConnectClient.SDK_UNAVAILABLE -> HealthConnectStatus.NotSupported
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.NotInstalled
            HealthConnectClient.SDK_AVAILABLE -> {
                val granted = getGrantedPermissions()
                val grantedCount = requiredPermissions.count { it in granted }
                when {
                    grantedCount == requiredPermissions.size -> HealthConnectStatus.AvailableAllGranted
                    grantedCount > 0 -> HealthConnectStatus.AvailablePartiallyGranted(
                        grantedCount = grantedCount,
                        totalCount = requiredPermissions.size
                    )
                    else -> HealthConnectStatus.AvailableNotGranted
                }
            }
            else -> HealthConnectStatus.NotSupported
        }
    }

    suspend fun readWakeUpTelemetry(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WakeUpTelemetry {
        val today = now.atZone(zoneId).toLocalDate()
        val yesterday = today.minusDays(1)

        if (HealthConnectClient.getSdkStatus(appContext) != HealthConnectClient.SDK_AVAILABLE) {
            return WakeUpTelemetry(
                today = today,
                sleep = SleepTelemetry(),
                movement = MovementTelemetry(date = yesterday)
            )
        }

        val client = HealthConnectClient.getOrCreate(appContext)
        val granted = getGrantedPermissions()

        val sleepTelemetry = readSleepTelemetry(client, granted, now, today, zoneId)
        val (yesterdayActiveKcal, avg7DayActiveKcal) = read7DayActiveCalories(client, granted, today)
        val (yesterdaySteps, avg7DaySteps) = read7DaySteps(client, granted, today)
        val yesterdayTotalKcal = readYesterdayTotalCalories(client, granted, yesterday, today, zoneId)
        val yesterdayDistanceKm = readYesterdayDistanceKm(client, granted, yesterday, today, zoneId)
        val (latestRestingBpm, avg7DayRestingBpm) = readRestingHeartRate(client, granted, now)
        val (yesterdayMinHr, yesterdayAvgHr, yesterdayMaxHr) = readYesterdayHeartRate(
            client, granted, yesterday, today, zoneId
        )
        val (dedicatedWorkouts, yesterdayAutoWalks) = readWorkouts(
            client, granted, now, yesterday, zoneId
        )

        return WakeUpTelemetry(
            today = today,
            sleep = sleepTelemetry,
            movement = MovementTelemetry(
                date = yesterday,
                yesterdayActiveKcal = yesterdayActiveKcal,
                avg7DayActiveKcal = avg7DayActiveKcal,
                yesterdayTotalKcal = yesterdayTotalKcal,
                yesterdayDistanceKm = yesterdayDistanceKm,
                yesterdaySteps = yesterdaySteps,
                avg7DaySteps = avg7DaySteps,
                latestRestingBpm = latestRestingBpm,
                avg7DayRestingBpm = avg7DayRestingBpm,
                yesterdayMinHr = yesterdayMinHr,
                yesterdayAvgHr = yesterdayAvgHr,
                yesterdayMaxHr = yesterdayMaxHr,
                yesterdayAutoWalks = yesterdayAutoWalks
            ),
            dedicatedWorkouts = dedicatedWorkouts
        )
    }

    private suspend fun readSleepTelemetry(
        client: HealthConnectClient,
        granted: Set<String>,
        now: Instant,
        today: LocalDate,
        zoneId: ZoneId
    ): SleepTelemetry {
        if (sleepReadPermission !in granted) return SleepTelemetry()
        return runCatching {
            val queryStart = today.minusDays(7).atStartOfDay(zoneId).toInstant()
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(queryStart, now)
                )
            )
            val rawSessions = response.records.map { record ->
                RawSleepSession(
                    startTime = record.startTime,
                    endTime = record.endTime,
                    stages = summarizeSleepStages(record.stages)
                )
            }
            SleepConsistencyCalculator.compute(rawSessions, now, zoneId)
        }.getOrDefault(SleepTelemetry())
    }

    private suspend fun read7DayActiveCalories(
        client: HealthConnectClient,
        granted: Set<String>,
        today: LocalDate
    ): Pair<Int?, Int?> {
        if (activeCaloriesReadPermission !in granted) return null to null
        return runCatching {
            val yesterday = today.minusDays(1)
            val startLocal = today.minusDays(7).atStartOfDay()
            val endLocal = today.atStartOfDay()
            val buckets = client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startLocal, endLocal),
                    timeRangeSlicer = Period.ofDays(1)
                )
            )
            val dailyTotals = mutableMapOf<LocalDate, Double>()
            for (bucket in buckets) {
                val kcal = bucket.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                if (kcal != null && kcal > 0.0) {
                    dailyTotals[bucket.startTime.toLocalDate()] = kcal
                }
            }
            val yesterdayVal = dailyTotals[yesterday]?.roundToInt()
            val avgVal = if (dailyTotals.isNotEmpty()) {
                dailyTotals.values.average().roundToInt()
            } else {
                null
            }
            yesterdayVal to avgVal
        }.getOrDefault(null to null)
    }

    private suspend fun read7DaySteps(
        client: HealthConnectClient,
        granted: Set<String>,
        today: LocalDate
    ): Pair<Long?, Long?> {
        if (stepsReadPermission !in granted) return null to null
        return runCatching {
            val yesterday = today.minusDays(1)
            val startLocal: LocalDateTime = today.minusDays(7).atStartOfDay()
            val endLocal: LocalDateTime = today.atStartOfDay()
            val buckets = client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startLocal, endLocal),
                    timeRangeSlicer = Period.ofDays(1)
                )
            )
            val dailyTotals = mutableMapOf<LocalDate, Long>()
            for (bucket in buckets) {
                val count = bucket.result[StepsRecord.COUNT_TOTAL]
                if (count != null && count > 0L) {
                    dailyTotals[bucket.startTime.toLocalDate()] = count
                }
            }
            val yesterdayVal = dailyTotals[yesterday]
            val avgVal = if (dailyTotals.isNotEmpty()) {
                dailyTotals.values.average().toLong()
            } else {
                null
            }
            yesterdayVal to avgVal
        }.getOrDefault(null to null)
    }

    private suspend fun readYesterdayTotalCalories(
        client: HealthConnectClient,
        granted: Set<String>,
        yesterday: LocalDate,
        today: LocalDate,
        zoneId: ZoneId
    ): Int? {
        if (totalCaloriesReadPermission !in granted) return null
        return runCatching {
            val result = client.aggregate(
                AggregateRequest(
                    metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(
                        yesterday.atStartOfDay(zoneId).toInstant(),
                        today.atStartOfDay(zoneId).toInstant()
                    )
                )
            )
            result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories?.roundToInt()
        }.getOrNull()
    }

    private suspend fun readYesterdayDistanceKm(
        client: HealthConnectClient,
        granted: Set<String>,
        yesterday: LocalDate,
        today: LocalDate,
        zoneId: ZoneId
    ): Double? {
        if (distanceReadPermission !in granted) return null
        return runCatching {
            val result = client.aggregate(
                AggregateRequest(
                    metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(
                        yesterday.atStartOfDay(zoneId).toInstant(),
                        today.atStartOfDay(zoneId).toInstant()
                    )
                )
            )
            result[DistanceRecord.DISTANCE_TOTAL]?.inKilometers
        }.getOrNull()
    }

    private suspend fun readRestingHeartRate(
        client: HealthConnectClient,
        granted: Set<String>,
        now: Instant
    ): Pair<Int?, Int?> {
        if (restingHeartRateReadPermission !in granted) return null to null
        return runCatching {
            val sevenDaysAgo = now.minus(Duration.ofDays(7))
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = RestingHeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(sevenDaysAgo, now)
                )
            )
            val records = response.records
            if (records.isEmpty()) return@runCatching null to null
            val latest = records.maxByOrNull { it.time }?.beatsPerMinute?.toInt()
            val avg = records.map { it.beatsPerMinute.toDouble() }.average().roundToInt()
            latest to avg
        }.getOrDefault(null to null)
    }

    private suspend fun readYesterdayHeartRate(
        client: HealthConnectClient,
        granted: Set<String>,
        yesterday: LocalDate,
        today: LocalDate,
        zoneId: ZoneId
    ): Triple<Int?, Int?, Int?> {
        if (heartRateReadPermission !in granted) return Triple(null, null, null)
        return runCatching {
            val result = client.aggregate(
                AggregateRequest(
                    metrics = setOf(
                        HeartRateRecord.BPM_MIN,
                        HeartRateRecord.BPM_AVG,
                        HeartRateRecord.BPM_MAX
                    ),
                    timeRangeFilter = TimeRangeFilter.between(
                        yesterday.atStartOfDay(zoneId).toInstant(),
                        today.atStartOfDay(zoneId).toInstant()
                    )
                )
            )
            Triple(
                result[HeartRateRecord.BPM_MIN]?.toInt(),
                result[HeartRateRecord.BPM_AVG]?.toInt(),
                result[HeartRateRecord.BPM_MAX]?.toInt()
            )
        }.getOrDefault(Triple(null, null, null))
    }

    private suspend fun readWorkouts(
        client: HealthConnectClient,
        granted: Set<String>,
        now: Instant,
        yesterday: LocalDate,
        zoneId: ZoneId
    ): Pair<List<DedicatedWorkoutEntry>, AutoWalkSummary> {
        if (exerciseReadPermission !in granted) {
            return emptyList<DedicatedWorkoutEntry>() to AutoWalkSummary()
        }
        return runCatching {
            val sevenDaysAgo = now.minus(Duration.ofDays(7))
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(sevenDaysAgo, now)
                )
            )
            val rawSessions = response.records.map { record ->
                RawExerciseSession(
                    startTime = record.startTime,
                    endTime = record.endTime,
                    isWalking = record.exerciseType == ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
                    exerciseTypeName = exerciseTypeLabel(record.exerciseType),
                    title = record.title,
                    notes = record.notes,
                    originPackage = record.metadata.dataOrigin.packageName
                )
            }
            val (mergedWindows, autoWalks) = WorkoutProcessor.processSessions(
                sessions = rawSessions,
                yesterday = yesterday,
                zoneId = zoneId
            )

            val metrics = buildSet<AggregateMetric<*>> {
                if (activeCaloriesReadPermission in granted) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
                if (heartRateReadPermission in granted) {
                    add(HeartRateRecord.BPM_AVG)
                    add(HeartRateRecord.BPM_MAX)
                }
            }

            val entries = mergedWindows.map { window ->
                val agg = if (metrics.isNotEmpty() && window.metricsWindowEnd.isAfter(window.metricsWindowStart)) {
                    runCatching {
                        client.aggregate(
                            AggregateRequest(
                                metrics = metrics,
                                timeRangeFilter = TimeRangeFilter.between(
                                    window.metricsWindowStart,
                                    window.metricsWindowEnd
                                )
                            )
                        )
                    }.getOrNull()
                } else {
                    null
                }

                DedicatedWorkoutEntry(
                    date = window.date,
                    sourceTag = window.sourceTag,
                    activityLabel = window.activityLabel,
                    durationMinutes = window.durationMinutes,
                    activeKcal = agg?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
                        ?.inKilocalories?.roundToInt(),
                    avgHr = agg?.get(HeartRateRecord.BPM_AVG)?.toInt(),
                    maxHr = agg?.get(HeartRateRecord.BPM_MAX)?.toInt()
                )
            }

            entries to autoWalks
        }.getOrDefault(emptyList<DedicatedWorkoutEntry>() to AutoWalkSummary())
    }

    private suspend fun getGrantedPermissions(): Set<String> {
        return runCatching {
            val client = HealthConnectClient.getOrCreate(appContext)
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())
    }

    private fun summarizeSleepStages(stages: List<SleepSessionRecord.Stage>): Map<SleepStageCategory, Long> {
        if (stages.isEmpty()) return emptyMap()
        val grouped = mutableMapOf<SleepStageCategory, Long>()
        for (stage in stages) {
            val category = when (stage.stage) {
                SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageCategory.DEEP
                SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStageCategory.LIGHT
                SleepSessionRecord.STAGE_TYPE_REM -> SleepStageCategory.REM
                SleepSessionRecord.STAGE_TYPE_AWAKE,
                SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageCategory.AWAKE
                else -> SleepStageCategory.OTHER
            }
            val mins = Duration.between(stage.startTime, stage.endTime).toMinutes().coerceAtLeast(0L)
            grouped[category] = (grouped[category] ?: 0L) + mins
        }
        return grouped
    }

    private fun exerciseTypeLabel(exerciseType: Int): String = when (exerciseType) {
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill Running"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Stationary Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Pool Swimming"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Open Water Swimming"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength Training"
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Weightlifting"
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "Calisthenics"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> "Pilates"
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing"
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING -> "Stair Climbing"
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> "Stretching"
        ExerciseSessionRecord.EXERCISE_TYPE_TENNIS -> "Tennis"
        ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON -> "Badminton"
        ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> "Basketball"
        ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> "Soccer"
        ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> "Dancing"
        ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> "Boxing"
        ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS -> "Martial Arts"
        ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING -> "Rock Climbing"
        ExerciseSessionRecord.EXERCISE_TYPE_SKIING -> "Skiing"
        ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING -> "Snowboarding"
        ExerciseSessionRecord.EXERCISE_TYPE_GOLF -> "Golf"
        else -> "Workout"
    }
}
