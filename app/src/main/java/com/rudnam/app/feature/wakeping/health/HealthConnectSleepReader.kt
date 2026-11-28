package com.rudnam.app.feature.wakeping.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.rudnam.app.feature.wakeping.domain.SleepSessionSummaryData
import com.rudnam.app.feature.wakeping.domain.SleepStageSummary
import com.rudnam.app.feature.wakeping.domain.SleepSummaryFormatter
import com.rudnam.app.feature.wakeping.domain.WorkoutSessionSummaryData
import com.rudnam.app.feature.wakeping.domain.WorkoutSummaryFormatter
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

sealed interface HealthConnectStatus {
    data object AvailableAllGranted : HealthConnectStatus
    data class AvailablePartiallyGranted(
        val sleepGranted: Boolean,
        val exerciseGranted: Boolean
    ) : HealthConnectStatus
    data object AvailableNotGranted : HealthConnectStatus
    data object NotInstalled : HealthConnectStatus
    data object NotSupported : HealthConnectStatus
}

class HealthConnectSleepReader(context: Context) {

    private val appContext = context.applicationContext

    val sleepReadPermission: String =
        HealthPermission.getReadPermission(SleepSessionRecord::class)

    val exerciseReadPermission: String =
        HealthPermission.getReadPermission(ExerciseSessionRecord::class)

    val requiredPermissions: Set<String> = setOf(sleepReadPermission, exerciseReadPermission)

    suspend fun getStatus(): HealthConnectStatus {
        return when (HealthConnectClient.getSdkStatus(appContext)) {
            HealthConnectClient.SDK_UNAVAILABLE -> HealthConnectStatus.NotSupported
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectStatus.NotInstalled
            HealthConnectClient.SDK_AVAILABLE -> {
                val granted = getGrantedPermissions()
                val sleepGranted = sleepReadPermission in granted
                val exerciseGranted = exerciseReadPermission in granted
                when {
                    sleepGranted && exerciseGranted -> HealthConnectStatus.AvailableAllGranted
                    sleepGranted || exerciseGranted -> HealthConnectStatus.AvailablePartiallyGranted(
                        sleepGranted = sleepGranted,
                        exerciseGranted = exerciseGranted
                    )
                    else -> HealthConnectStatus.AvailableNotGranted
                }
            }
            else -> HealthConnectStatus.NotSupported
        }
    }

    suspend fun readRecentSleepSummary(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (HealthConnectClient.getSdkStatus(appContext) != HealthConnectClient.SDK_AVAILABLE) {
            return SleepSummaryFormatter.NO_SLEEP_DATA_MESSAGE
        }
        val granted = getGrantedPermissions()
        if (sleepReadPermission !in granted) {
            return SleepSummaryFormatter.NO_SLEEP_DATA_MESSAGE
        }

        return runCatching {
            val client = HealthConnectClient.getOrCreate(appContext)
            val twelveHoursAgo = now.minus(Duration.ofHours(12))
            // Query a wider 24h window so sessions that started earlier but ended in the last 12h are included.
            val queryStart = now.minus(Duration.ofHours(24))
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(queryStart, now)
                )
            )
            val recentSessions = response.records
                .filter { !it.endTime.isBefore(twelveHoursAgo) && !it.endTime.isAfter(now) }
                .map { record ->
                    SleepSessionSummaryData(
                        startTime = record.startTime,
                        endTime = record.endTime,
                        stages = summarizeStages(record.stages)
                    )
                }

            SleepSummaryFormatter.formatSessions(recentSessions, zoneId)
        }.getOrDefault(SleepSummaryFormatter.NO_SLEEP_DATA_MESSAGE)
    }

    suspend fun readRecentWorkoutsSummary(
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val emptyFormatted = WorkoutSummaryFormatter.formatWorkouts(emptyList(), zoneId)
        if (HealthConnectClient.getSdkStatus(appContext) != HealthConnectClient.SDK_AVAILABLE) {
            return emptyFormatted
        }
        val granted = getGrantedPermissions()
        if (exerciseReadPermission !in granted) {
            return emptyFormatted
        }

        return runCatching {
            val client = HealthConnectClient.getOrCreate(appContext)
            val sevenDaysAgo = now.minus(Duration.ofDays(7))
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(sevenDaysAgo, now)
                )
            )
            val workouts = response.records.map { record ->
                WorkoutSessionSummaryData(
                    startTime = record.startTime,
                    endTime = record.endTime,
                    exerciseTypeName = exerciseTypeLabel(record.exerciseType)
                )
            }
            WorkoutSummaryFormatter.formatWorkouts(workouts, zoneId)
        }.getOrDefault(emptyFormatted)
    }

    private suspend fun getGrantedPermissions(): Set<String> {
        return runCatching {
            val client = HealthConnectClient.getOrCreate(appContext)
            client.permissionController.getGrantedPermissions()
        }.getOrDefault(emptySet())
    }

    private fun summarizeStages(stages: List<SleepSessionRecord.Stage>): List<SleepStageSummary> {
        if (stages.isEmpty()) return emptyList()

        val grouped = linkedMapOf<String, Long>()
        for (stage in stages) {
            val label = stageLabel(stage.stage)
            val mins = Duration.between(stage.startTime, stage.endTime).toMinutes().coerceAtLeast(0)
            grouped[label] = (grouped[label] ?: 0L) + mins
        }
        return grouped.entries
            .filter { it.value > 0L }
            .map { SleepStageSummary(label = it.key, durationMinutes = it.value) }
    }

    private fun stageLabel(stageType: Int): String = when (stageType) {
        SleepSessionRecord.STAGE_TYPE_AWAKE -> "Awake"
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> "Sleeping"
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> "Out of bed"
        SleepSessionRecord.STAGE_TYPE_LIGHT -> "Light"
        SleepSessionRecord.STAGE_TYPE_DEEP -> "Deep"
        SleepSessionRecord.STAGE_TYPE_REM -> "REM"
        else -> "Unknown"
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
