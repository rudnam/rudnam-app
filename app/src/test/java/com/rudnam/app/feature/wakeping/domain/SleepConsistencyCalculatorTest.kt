package com.rudnam.app.feature.wakeping.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

class SleepConsistencyCalculatorTest {

    @Test
    fun `computes last night sleep, 7-day average duration, and average wake time`() {
        val now = Instant.parse("2026-11-28T07:30:00Z")
        val sessions = listOf(
            RawSleepSession(
                startTime = Instant.parse("2026-11-26T23:00:00Z"),
                endTime = Instant.parse("2026-11-27T06:00:00Z"),
                stages = mapOf(SleepStageCategory.DEEP to 90L)
            ),
            RawSleepSession(
                startTime = Instant.parse("2026-11-27T23:00:00Z"),
                endTime = Instant.parse("2026-11-28T07:00:00Z"),
                stages = mapOf(
                    SleepStageCategory.DEEP to 100L,
                    SleepStageCategory.LIGHT to 240L,
                    SleepStageCategory.REM to 120L,
                    SleepStageCategory.AWAKE to 20L
                )
            )
        )

        val telemetry = SleepConsistencyCalculator.compute(sessions, now, ZoneOffset.UTC)

        assertNotNull(telemetry.lastNight)
        assertEquals(Instant.parse("2026-11-28T07:00:00Z"), telemetry.lastNight?.endTime)
        // Average of 7h (420m) and 8h (480m) = 450m (7h 30m)
        assertEquals(450L, telemetry.avgDurationMinutes)
        // Mean of 06:00 and 07:00 = 06:30
        assertEquals(LocalTime.of(6, 30), telemetry.avgWakeTime)
    }
}
