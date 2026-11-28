package com.rudnam.app.feature.wakeping.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

enum class SleepStageCategory {
    DEEP,
    LIGHT,
    REM,
    AWAKE,
    OTHER
}

data class RawSleepSession(
    val startTime: Instant,
    val endTime: Instant,
    val stages: Map<SleepStageCategory, Long> = emptyMap()
)

data class RawExerciseSession(
    val startTime: Instant,
    val endTime: Instant,
    val isWalking: Boolean,
    val exerciseTypeName: String,
    val title: String?,
    val notes: String?,
    val originPackage: String
)

data class MergedWorkoutWindow(
    val date: LocalDate,
    val sourceTag: String,
    val activityLabel: String,
    val startTime: Instant,
    val endTime: Instant,
    val metricsWindowStart: Instant,
    val metricsWindowEnd: Instant,
    val durationMinutes: Long
)

data class DedicatedWorkoutEntry(
    val date: LocalDate,
    val sourceTag: String,
    val activityLabel: String,
    val durationMinutes: Long,
    val activeKcal: Int? = null,
    val avgHr: Int? = null,
    val maxHr: Int? = null
)

data class AutoWalkSummary(
    val sessionCount: Int = 0,
    val totalMinutes: Long = 0L
)

data class SleepTelemetry(
    val lastNight: RawSleepSession? = null,
    val avgDurationMinutes: Long? = null,
    val avgWakeTime: LocalTime? = null
)

data class MovementTelemetry(
    val date: LocalDate,
    val yesterdayActiveKcal: Int? = null,
    val avg7DayActiveKcal: Int? = null,
    val yesterdayTotalKcal: Int? = null,
    val yesterdayDistanceKm: Double? = null,
    val yesterdaySteps: Long? = null,
    val avg7DaySteps: Long? = null,
    val latestRestingBpm: Int? = null,
    val avg7DayRestingBpm: Int? = null,
    val yesterdayMinHr: Int? = null,
    val yesterdayAvgHr: Int? = null,
    val yesterdayMaxHr: Int? = null,
    val yesterdayAutoWalks: AutoWalkSummary = AutoWalkSummary()
)

data class WakeUpTelemetry(
    val today: LocalDate,
    val sleep: SleepTelemetry,
    val movement: MovementTelemetry,
    val dedicatedWorkouts: List<DedicatedWorkoutEntry> = emptyList()
)
