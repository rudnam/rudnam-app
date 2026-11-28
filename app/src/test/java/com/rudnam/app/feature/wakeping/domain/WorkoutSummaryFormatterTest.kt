package com.rudnam.app.feature.wakeping.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class WorkoutSummaryFormatterTest {

    @Test
    fun `empty workouts returns None recorded`() {
        val formatted = WorkoutSummaryFormatter.formatWorkouts(emptyList(), ZoneOffset.UTC)
        assertEquals("Workouts (Last 7 Days):\nNone recorded", formatted)
    }

    @Test
    fun `formats workouts sorted newest first with date type and duration`() {
        val older = WorkoutSessionSummaryData(
            startTime = Instant.parse("2026-11-24T07:00:00Z"),
            endTime = Instant.parse("2026-11-24T07:45:00Z"),
            exerciseTypeName = "Running"
        )
        val newer = WorkoutSessionSummaryData(
            startTime = Instant.parse("2026-11-27T18:00:00Z"),
            endTime = Instant.parse("2026-11-27T19:05:00Z"),
            exerciseTypeName = "Strength Training"
        )

        val formatted = WorkoutSummaryFormatter.formatWorkouts(listOf(older, newer), ZoneOffset.UTC)
        val expected = """
            Workouts (Last 7 Days):
            • 2026-11-27 — Strength Training (65 min)
            • 2026-11-24 — Running (45 min)
        """.trimIndent()
        assertEquals(expected, formatted)
    }
}
