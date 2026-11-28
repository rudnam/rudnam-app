package com.rudnam.app.feature.wakeping.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SleepStageSummary(
    val label: String,
    val durationMinutes: Long
)

data class SleepSessionSummaryData(
    val startTime: Instant,
    val endTime: Instant,
    val stages: List<SleepStageSummary> = emptyList()
)

object SleepSummaryFormatter {

    const val NO_SLEEP_DATA_MESSAGE = "Sleep data not synced yet"
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)

    fun formatSessions(
        sessions: List<SleepSessionSummaryData>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        if (sessions.isEmpty()) return NO_SLEEP_DATA_MESSAGE

        val sorted = sessions.sortedByDescending { it.endTime }
        return sorted.joinToString(separator = "\n\n") { session ->
            val startLocal = session.startTime.atZone(zoneId).toLocalDateTime()
            val endLocal = session.endTime.atZone(zoneId).toLocalDateTime()
            val totalMinutes = Duration.between(session.startTime, session.endTime).toMinutes().coerceAtLeast(0)

            buildString {
                appendLine("Sleep session:")
                appendLine("• Start: ${startLocal.format(TIME_FORMATTER)}")
                appendLine("• End: ${endLocal.format(TIME_FORMATTER)}")
                append("• Duration: ${formatDuration(totalMinutes)}")
                if (session.stages.isNotEmpty()) {
                    appendLine()
                    val stageText = session.stages.joinToString(", ") { stage ->
                        "${stage.label}: ${formatDuration(stage.durationMinutes)}"
                    }
                    append("• Stages: $stageText")
                }
            }
        }
    }

    fun formatDuration(totalMinutes: Long): String {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }
}
