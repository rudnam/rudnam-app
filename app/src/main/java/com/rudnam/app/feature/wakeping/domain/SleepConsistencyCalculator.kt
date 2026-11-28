package com.rudnam.app.feature.wakeping.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object SleepConsistencyCalculator {

    private const val MINUTES_PER_DAY = 24 * 60

    fun compute(
        sessions: List<RawSleepSession>,
        now: Instant,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): SleepTelemetry {
        if (sessions.isEmpty()) return SleepTelemetry()

        val lastNightCutoff = now.minus(Duration.ofHours(18))
        val today = now.atZone(zoneId).toLocalDate()

        val lastNight = sessions
            .filter { !it.endTime.isBefore(lastNightCutoff) && !it.endTime.isAfter(now) }
            .maxByOrNull { it.endTime }
            ?: sessions.filter { it.endTime.atZone(zoneId).toLocalDate() == today }
                .maxByOrNull { it.endTime }

        val sevenDaysAgoDate = today.minusDays(6)
        val byWakeDate = sessions
            .filter { session ->
                val wakeDate = session.endTime.atZone(zoneId).toLocalDate()
                !wakeDate.isBefore(sevenDaysAgoDate) && !wakeDate.isAfter(today)
            }
            .groupBy { it.endTime.atZone(zoneId).toLocalDate() }

        if (byWakeDate.isEmpty()) {
            return SleepTelemetry(lastNight = lastNight)
        }

        val dailyDurations = byWakeDate.values.map { daySessions ->
            daySessions.sumOf { Duration.between(it.startTime, it.endTime).toMinutes().coerceAtLeast(0L) }
        }
        val avgDurationMinutes = dailyDurations.average().toLong()

        val wakeTimes = byWakeDate.values.mapNotNull { daySessions ->
            daySessions.maxByOrNull { it.endTime }?.endTime?.atZone(zoneId)?.toLocalTime()
        }
        val avgWakeTime = computeCircularMeanTime(wakeTimes)

        return SleepTelemetry(
            lastNight = lastNight,
            avgDurationMinutes = avgDurationMinutes,
            avgWakeTime = avgWakeTime
        )
    }

    private fun computeCircularMeanTime(times: List<LocalTime>): LocalTime? {
        if (times.isEmpty()) return null
        var sumSin = 0.0
        var sumCos = 0.0
        for (time in times) {
            val minutes = time.hour * 60 + time.minute
            val angle = 2.0 * PI * minutes.toDouble() / MINUTES_PER_DAY.toDouble()
            sumSin += sin(angle)
            sumCos += cos(angle)
        }
        var meanAngle = atan2(sumSin / times.size, sumCos / times.size)
        if (meanAngle < 0.0) {
            meanAngle += 2.0 * PI
        }
        val meanMinutes = ((meanAngle / (2.0 * PI)) * MINUTES_PER_DAY).roundToInt() % MINUTES_PER_DAY
        return LocalTime.of(meanMinutes / 60, meanMinutes % 60)
    }
}
