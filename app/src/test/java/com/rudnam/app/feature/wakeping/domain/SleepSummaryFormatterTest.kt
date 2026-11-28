package com.rudnam.app.feature.wakeping.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class SleepSummaryFormatterTest {

    @Test
    fun `empty sessions returns fallback message`() {
        assertEquals(
            SleepSummaryFormatter.NO_SLEEP_DATA_MESSAGE,
            SleepSummaryFormatter.formatSessions(emptyList())
        )
    }

    @Test
    fun `formats session start end duration and stages`() {
        val session = SleepSessionSummaryData(
            startTime = Instant.parse("2026-11-27T23:00:00Z"),
            endTime = Instant.parse("2026-11-28T06:30:00Z"),
            stages = listOf(
                SleepStageSummary("Deep", 90),
                SleepStageSummary("REM", 105),
                SleepStageSummary("Light", 255)
            )
        )

        val formatted = SleepSummaryFormatter.formatSessions(listOf(session), ZoneOffset.UTC)
        assertTrue(formatted.contains("Start: 2026-11-27 23:00"))
        assertTrue(formatted.contains("End: 2026-11-28 06:30"))
        assertTrue(formatted.contains("Duration: 7h 30m"))
        assertTrue(formatted.contains("Deep: 1h 30m"))
        assertTrue(formatted.contains("REM: 1h 45m"))
        assertTrue(formatted.contains("Light: 4h 15m"))
    }
}
