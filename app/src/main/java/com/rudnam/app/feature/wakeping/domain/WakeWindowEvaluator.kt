package com.rudnam.app.feature.wakeping.domain

import com.rudnam.app.feature.wakeping.data.WakePingSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

sealed interface WakeTriggerDecision {
    data object Send : WakeTriggerDecision
    data class Skip(val reason: String) : WakeTriggerDecision
}

object WakeWindowEvaluator {

    fun isWithinWindow(
        localTime: LocalTime,
        windowStartMinutes: Int,
        windowEndMinutes: Int
    ): Boolean {
        val currentMinutes = localTime.hour * 60 + localTime.minute
        return if (windowStartMinutes <= windowEndMinutes) {
            currentMinutes in windowStartMinutes..windowEndMinutes
        } else {
            // Supports overnight windows if ever configured (e.g., 22:00 - 06:00).
            currentMinutes >= windowStartMinutes || currentMinutes <= windowEndMinutes
        }
    }

    fun evaluateTrigger(
        settings: WakePingSettings,
        appPassword: String,
        now: LocalDateTime
    ): WakeTriggerDecision {
        if (!settings.enabled) {
            return WakeTriggerDecision.Skip("Wake-Up Ping is disabled")
        }
        if (settings.gmailAddress.isBlank() || appPassword.isBlank()) {
            return WakeTriggerDecision.Skip("Gmail credentials are not configured")
        }
        val today: LocalDate = now.toLocalDate()
        if (settings.lastSentDate == today.toString()) {
            return WakeTriggerDecision.Skip("Already sent today ($today)")
        }
        if (!isWithinWindow(now.toLocalTime(), settings.windowStartMinutes, settings.windowEndMinutes)) {
            return WakeTriggerDecision.Skip(
                "Outside morning window (${formatMinutes(settings.windowStartMinutes)}–${formatMinutes(settings.windowEndMinutes)})"
            )
        }
        return WakeTriggerDecision.Send
    }

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val hours = clamped / 60
        val minutes = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hours, minutes)
    }
}
