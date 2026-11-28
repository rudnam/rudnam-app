package com.rudnam.app.feature.wakeping.domain

import com.rudnam.app.feature.wakeping.data.WakePingSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class WakeWindowEvaluatorTest {

    @Test
    fun `isWithinWindow includes boundaries and rejects outside`() {
        val start = 5 * 60
        val end = 11 * 60 + 30

        assertTrue(WakeWindowEvaluator.isWithinWindow(LocalTime.of(5, 0), start, end))
        assertTrue(WakeWindowEvaluator.isWithinWindow(LocalTime.of(8, 15), start, end))
        assertTrue(WakeWindowEvaluator.isWithinWindow(LocalTime.of(11, 30), start, end))

        assertFalse(WakeWindowEvaluator.isWithinWindow(LocalTime.of(4, 59), start, end))
        assertFalse(WakeWindowEvaluator.isWithinWindow(LocalTime.of(11, 31), start, end))
    }

    @Test
    fun `evaluateTrigger enforces enabled, credentials, once-per-day, and window`() {
        val now = LocalDateTime.of(2026, 11, 28, 7, 30)
        val baseSettings = WakePingSettings(
            enabled = true,
            gmailAddress = "me@gmail.com",
            lastSentDate = null
        )

        assertEquals(
            WakeTriggerDecision.Send,
            WakeWindowEvaluator.evaluateTrigger(baseSettings, "abcd efgh ijkl mnop", now)
        )

        val alreadySent = baseSettings.copy(lastSentDate = "2026-11-28")
        assertTrue(
            WakeWindowEvaluator.evaluateTrigger(alreadySent, "pass", now) is WakeTriggerDecision.Skip
        )

        val disabled = baseSettings.copy(enabled = false)
        assertTrue(
            WakeWindowEvaluator.evaluateTrigger(disabled, "pass", now) is WakeTriggerDecision.Skip
        )

        val outsideWindow = LocalDateTime.of(2026, 11, 28, 13, 0)
        assertTrue(
            WakeWindowEvaluator.evaluateTrigger(baseSettings, "pass", outsideWindow) is WakeTriggerDecision.Skip
        )
    }
}
