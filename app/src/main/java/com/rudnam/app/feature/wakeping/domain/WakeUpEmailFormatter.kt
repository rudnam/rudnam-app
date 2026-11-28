package com.rudnam.app.feature.wakeping.domain

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object WakeUpEmailFormatter {

    private val TIME_HM_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun formatSubject(subjectTag: String, today: LocalDate): String {
        val cleanTag = subjectTag.trim().ifBlank { "[WakeUp]" }
        return "$cleanTag $today"
    }

    fun formatBody(
        telemetry: WakeUpTelemetry,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = buildString {
        appendSleepSection(telemetry.sleep, zoneId)
        appendLine()
        appendMovementSection(telemetry.movement)
        appendLine()
        appendWorkoutsSection(telemetry.dedicatedWorkouts)
    }

    private fun StringBuilder.appendSleepSection(sleep: SleepTelemetry, zoneId: ZoneId) {
        appendLine("### Sleep")
        val lastNight = sleep.lastNight
        if (lastNight != null) {
            val durationMins = Duration.between(lastNight.startTime, lastNight.endTime).toMinutes().coerceAtLeast(0L)
            val bedStr = lastNight.startTime.atZone(zoneId).toLocalTime().format(TIME_HM_FORMATTER)
            val wakeStr = lastNight.endTime.atZone(zoneId).toLocalTime().format(TIME_HM_FORMATTER)
            appendLine("- **Last Night:** ${formatHoursMinutes(durationMins)} (Bed: $bedStr -> Wake: $wakeStr)")

            if (lastNight.stages.isNotEmpty()) {
                val deep = formatHoursMinutes(lastNight.stages[SleepStageCategory.DEEP] ?: 0L)
                val light = formatHoursMinutes(lastNight.stages[SleepStageCategory.LIGHT] ?: 0L)
                val rem = formatHoursMinutes(lastNight.stages[SleepStageCategory.REM] ?: 0L)
                val awakeMins = lastNight.stages[SleepStageCategory.AWAKE] ?: 0L
                appendLine("- **Stages:** Deep $deep | Light $light | REM $rem | Awake ${awakeMins}m")
            } else {
                appendLine("- **Stages:** N/A")
            }
        } else {
            appendLine("- **Last Night:** N/A")
            appendLine("- **Stages:** N/A")
        }

        val avgDurStr = sleep.avgDurationMinutes?.let { "${formatHoursMinutes(it)} duration" } ?: "N/A"
        val avgWakeStr = sleep.avgWakeTime?.format(TIME_HM_FORMATTER) ?: "N/A"
        appendLine("- **7-Day Avg:** $avgDurStr | Avg wake: $avgWakeStr")
    }

    private fun StringBuilder.appendMovementSection(movement: MovementTelemetry) {
        appendLine("### Yesterday's Movement & Recovery (${movement.date})")

        val activeStr = movement.yesterdayActiveKcal?.let { "$it kcal" } ?: "N/A"
        val activeAvgStr = movement.avg7DayActiveKcal?.let { "$it kcal" } ?: "N/A"
        appendLine("- **Active Calories:** $activeStr (7-day avg: $activeAvgStr)")

        val totalKcalStr = movement.yesterdayTotalKcal?.let { "$it kcal" } ?: "N/A"
        val distanceStr = movement.yesterdayDistanceKm?.let {
            String.format(Locale.US, "%.1f km", it)
        } ?: "N/A"
        appendLine("- **Total Calories / Distance:** $totalKcalStr | $distanceStr")

        val stepsStr = movement.yesterdaySteps?.let { "$it steps" } ?: "N/A"
        val stepsAvgStr = movement.avg7DaySteps?.let { "$it steps" } ?: "N/A"
        appendLine("- **Steps:** $stepsStr (7-day avg: $stepsAvgStr)")

        val restingStr = movement.latestRestingBpm?.let { "$it BPM" } ?: "N/A"
        val restingAvgStr = movement.avg7DayRestingBpm?.let { "$it BPM" } ?: "N/A"
        val minHr = movement.yesterdayMinHr?.toString() ?: "N/A"
        val avgHr = movement.yesterdayAvgHr?.toString() ?: "N/A"
        val maxHr = movement.yesterdayMaxHr?.toString() ?: "N/A"
        appendLine(
            "- **Heart Rate:** Resting $restingStr (7-day avg: $restingAvgStr) | Yesterday Min/Avg/Max: $minHr / $avgHr / $maxHr BPM"
        )

        val autoWalks = movement.yesterdayAutoWalks
        appendLine("- **Auto-Walks:** ${autoWalks.sessionCount} sessions (${autoWalks.totalMinutes} min total)")
    }

    private fun StringBuilder.appendWorkoutsSection(workouts: List<DedicatedWorkoutEntry>) {
        appendLine("### Dedicated Workouts (Last 7 Days — Target: 3/week)")
        appendLine("- **Count:** ${workouts.size} sessions")
        if (workouts.isEmpty()) {
            append("- None recorded")
        } else {
            workouts.forEachIndexed { index, workout ->
                val kcalStr = workout.activeKcal?.let { "$it kcal" } ?: "N/A"
                val hrStr = if (workout.avgHr != null && workout.maxHr != null) {
                    "${workout.avgHr}/${workout.maxHr} BPM"
                } else {
                    "N/A"
                }
                append("- ${workout.date} | ${workout.sourceTag} ${workout.activityLabel} | ${workout.durationMinutes} min | $kcalStr | $hrStr")
                if (index < workouts.lastIndex) {
                    appendLine()
                }
            }
        }
    }

    fun formatHoursMinutes(totalMinutes: Long): String {
        val clamped = totalMinutes.coerceAtLeast(0L)
        val hours = clamped / 60
        val minutes = clamped % 60
        return "${hours}h ${minutes}m"
    }
}
