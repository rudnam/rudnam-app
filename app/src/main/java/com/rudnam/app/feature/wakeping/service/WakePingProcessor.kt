package com.rudnam.app.feature.wakeping.service

import com.rudnam.app.feature.wakeping.data.WakePingRepository
import com.rudnam.app.feature.wakeping.domain.WakeTriggerDecision
import com.rudnam.app.feature.wakeping.domain.WakeWindowEvaluator
import com.rudnam.app.feature.wakeping.email.GmailSmtpSender
import com.rudnam.app.feature.wakeping.health.HealthConnectSleepReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class WakePingProcessor(
    private val repository: WakePingRepository,
    private val sleepReader: HealthConnectSleepReader,
    private val smtpSender: GmailSmtpSender
) {
    private val sendMutex = Mutex()
    private val timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z", Locale.US)

    suspend fun handleUserPresent(): Result<String> = sendMutex.withLock {
        val settings = repository.settingsFlow.first()
        val appPassword = repository.getAppPassword()
        val now = LocalDateTime.now()

        when (val decision = WakeWindowEvaluator.evaluateTrigger(settings, appPassword, now)) {
            is WakeTriggerDecision.Skip -> {
                return@withLock Result.success("Skipped: ${decision.reason}")
            }
            WakeTriggerDecision.Send -> Unit
        }

        val sleepSummary = sleepReader.readRecentSleepSummary()
        val workoutsSummary = sleepReader.readRecentWorkoutsSummary()
        val formattedTime = now.atZone(ZoneId.systemDefault()).format(timestampFormatter)
        val body = buildEmailBody(
            wakeTimestamp = formattedTime,
            sleepSummary = sleepSummary,
            workoutsSummary = workoutsSummary,
            isTest = false
        )

        val result = smtpSender.sendSelfEmail(
            gmailAddress = settings.gmailAddress,
            appPassword = appPassword,
            subject = settings.subjectTag,
            body = body
        )

        return@withLock result.fold(
            onSuccess = {
                val msg = "Wake-up ping sent at $formattedTime"
                repository.markSent(now.toLocalDate(), msg)
                Result.success(msg)
            },
            onFailure = { error ->
                val msg = error.message ?: "Failed to send wake-up email"
                repository.recordError(msg)
                Result.failure(error)
            }
        )
    }

    suspend fun sendTestEmail(): Result<String> = sendMutex.withLock {
        val settings = repository.settingsFlow.first()
        val appPassword = repository.getAppPassword()
        if (settings.gmailAddress.isBlank() || appPassword.isBlank()) {
            val msg = "Configure Gmail address and App Password first"
            repository.recordError(msg)
            return@withLock Result.failure(IllegalStateException(msg))
        }

        val now = LocalDateTime.now()
        val formattedTime = now.atZone(ZoneId.systemDefault()).format(timestampFormatter)
        val sleepSummary = sleepReader.readRecentSleepSummary()
        val workoutsSummary = sleepReader.readRecentWorkoutsSummary()
        val body = buildEmailBody(
            wakeTimestamp = formattedTime,
            sleepSummary = sleepSummary,
            workoutsSummary = workoutsSummary,
            isTest = true
        )

        val result = smtpSender.sendSelfEmail(
            gmailAddress = settings.gmailAddress,
            appPassword = appPassword,
            subject = settings.subjectTag,
            body = body
        )

        return@withLock result.fold(
            onSuccess = {
                val msg = "Test email sent at $formattedTime"
                repository.recordStatus(msg)
                Result.success(msg)
            },
            onFailure = { error ->
                val msg = error.message ?: "Test email failed"
                repository.recordError(msg)
                Result.failure(error)
            }
        )
    }

    private fun buildEmailBody(
        wakeTimestamp: String,
        sleepSummary: String,
        workoutsSummary: String,
        isTest: Boolean
    ): String = buildString {
        if (isTest) {
            appendLine("[Test Email from Rudnam]")
            appendLine()
        }
        appendLine("Wake-up detected: $wakeTimestamp")
        appendLine()
        appendLine(sleepSummary)
        appendLine()
        append(workoutsSummary)
    }
}
