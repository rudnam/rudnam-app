package com.rudnam.app.feature.wakeping.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WorkoutSessionSummaryData(
    val startTime: Instant,
    val endTime: Instant,
    val exerciseTypeName: String
)

object WorkoutSummaryFormatter {

    const val HEADER = "Workouts (Last 7 Days)"
    const val NONE_RECORDED_MESSAGE = "None recorded"
    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun formatWorkouts(
        sessions: List<WorkoutSessionSummaryData>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return buildString {
            appendLine("$HEADER:")
            if (sessions.isEmpty()) {
                append(NONE_RECORDED_MESSAGE)
            } else {
                val sorted = sessions.sortedByDescending { it.startTime }
                sorted.forEachIndexed { index, session ->
                    val dateStr = session.startTime.atZone(zoneId).toLocalDate().format(DATE_FORMATTER)
                    val durationMinutes = Duration.between(session.startTime, session.endTime)
                        .toMinutes()
                        .coerceAtLeast(0)
                    append("• $dateStr — ${session.exerciseTypeName} ($durationMinutes min)")
                    if (index < sorted.lastIndex) {
                        appendLine()
                    }
                }
            }
        }
    }
}
