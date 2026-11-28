package com.rudnam.app.feature.wakeping.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

class WakeUpEmailFormatterTest {

    @Test
    fun `formatSubject appends today date`() {
        assertEquals(
            "[WakeUp] 2026-11-28",
            WakeUpEmailFormatter.formatSubject("[WakeUp]", LocalDate.of(2026, 11, 28))
        )
    }

    @Test
    fun `formatBody renders all required markdown sections and N A fallbacks`() {
        val telemetry = WakeUpTelemetry(
            today = LocalDate.of(2026, 11, 28),
            sleep = SleepTelemetry(
                lastNight = RawSleepSession(
                    startTime = Instant.parse("2026-11-27T23:15:00Z"),
                    endTime = Instant.parse("2026-11-28T06:45:00Z"),
                    stages = mapOf(
                        SleepStageCategory.DEEP to 90L,
                        SleepStageCategory.LIGHT to 240L,
                        SleepStageCategory.REM to 105L,
                        SleepStageCategory.AWAKE to 15L
                    )
                ),
                avgDurationMinutes = 435L,
                avgWakeTime = LocalTime.of(6, 50)
            ),
            movement = MovementTelemetry(
                date = LocalDate.of(2026, 11, 27),
                yesterdayActiveKcal = 620,
                avg7DayActiveKcal = 540,
                yesterdayTotalKcal = 2350,
                yesterdayDistanceKm = 6.4,
                yesterdaySteps = 8420L,
                avg7DaySteps = 7900L,
                latestRestingBpm = 56,
                avg7DayRestingBpm = 58,
                yesterdayMinHr = 49,
                yesterdayAvgHr = 74,
                yesterdayMaxHr = 158,
                yesterdayAutoWalks = AutoWalkSummary(sessionCount = 3, totalMinutes = 34L)
            ),
            dedicatedWorkouts = listOf(
                DedicatedWorkoutEntry(
                    date = LocalDate.of(2026, 11, 27),
                    sourceTag = "[Hevy+Fitbit]",
                    activityLabel = "Upper Push",
                    durationMinutes = 58L,
                    activeKcal = 340,
                    avgHr = 128,
                    maxHr = 161
                )
            )
        )

        val body = WakeUpEmailFormatter.formatBody(telemetry, ZoneOffset.UTC)
        assertTrue(body.contains("### Sleep"))
        assertTrue(body.contains("- **Last Night:** 7h 30m (Bed: 23:15 -> Wake: 06:45)"))
        assertTrue(body.contains("- **Stages:** Deep 1h 30m | Light 4h 0m | REM 1h 45m | Awake 15m"))
        assertTrue(body.contains("- **7-Day Avg:** 7h 15m duration | Avg wake: 06:50"))
        assertTrue(body.contains("### Yesterday's Movement & Recovery (2026-11-27)"))
        assertTrue(body.contains("- **Active Calories:** 620 kcal (7-day avg: 540 kcal)"))
        assertTrue(body.contains("- **Total Calories / Distance:** 2350 kcal | 6.4 km"))
        assertTrue(body.contains("- **Steps:** 8420 steps (7-day avg: 7900 steps)"))
        assertTrue(body.contains("- **Heart Rate:** Resting 56 BPM (7-day avg: 58 BPM) | Yesterday Min/Avg/Max: 49 / 74 / 158 BPM"))
        assertTrue(body.contains("- **Auto-Walks:** 3 sessions (34 min total)"))
        assertTrue(body.contains("### Dedicated Workouts (Last 7 Days — Target: 3/week)"))
        assertTrue(body.contains("- **Count:** 1 sessions"))
        assertTrue(body.contains("- 2026-11-27 | [Hevy+Fitbit] Upper Push | 58 min | 340 kcal | 128/161 BPM"))
    }
}
