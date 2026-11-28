package com.rudnam.app.feature.wakeping.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.min

object WorkoutProcessor {

    private const val AUTO_WALK_THRESHOLD_MINUTES = 25L
    private const val OVERLAP_THRESHOLD = 0.70

    fun sourceTagForPackage(packageName: String): String {
        val lower = packageName.lowercase(Locale.US)
        return when {
            lower == "com.hevy" || "hevy" in lower -> "[Hevy]"
            "fitbit" in lower -> "[Fitbit]"
            "google.android.apps.fitness" in lower -> "[Google Fit]"
            "strava" in lower -> "[Strava]"
            "garmin" in lower -> "[Garmin]"
            else -> {
                val segment = packageName.substringAfterLast('.').trim()
                if (segment.isBlank()) "[Other]"
                else "[${segment.replaceFirstChar { it.uppercase(Locale.US) }}]"
            }
        }
    }

    fun buildActivityLabel(session: RawExerciseSession, isHevy: Boolean): String {
        val cleanTitle = session.title?.trim()?.takeIf { it.isNotEmpty() }
        val firstNoteLine = session.notes
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotEmpty() }

        return if (isHevy) {
            when {
                cleanTitle != null && firstNoteLine != null && !firstNoteLine.equals(cleanTitle, ignoreCase = true) ->
                    "$cleanTitle — $firstNoteLine"
                cleanTitle != null -> cleanTitle
                firstNoteLine != null -> firstNoteLine
                else -> session.exerciseTypeName
            }
        } else {
            if (cleanTitle != null && !cleanTitle.equals(session.exerciseTypeName, ignoreCase = true)) {
                "${session.exerciseTypeName} ($cleanTitle)"
            } else {
                session.exerciseTypeName
            }
        }
    }

    fun overlapRatio(
        aStart: Instant,
        aEnd: Instant,
        bStart: Instant,
        bEnd: Instant
    ): Double {
        val durA = Duration.between(aStart, aEnd).toMillis()
        val durB = Duration.between(bStart, bEnd).toMillis()
        val minDur = min(durA, durB)
        if (minDur <= 0L) return 0.0

        val overlapStart = maxOf(aStart, bStart)
        val overlapEnd = minOf(aEnd, bEnd)
        val overlapMs = Duration.between(overlapStart, overlapEnd).toMillis()
        if (overlapMs <= 0L) return 0.0

        return overlapMs.toDouble() / minDur.toDouble()
    }

    fun processSessions(
        sessions: List<RawExerciseSession>,
        yesterday: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Pair<List<MergedWorkoutWindow>, AutoWalkSummary> {
        if (sessions.isEmpty()) return emptyList<MergedWorkoutWindow>() to AutoWalkSummary()

        val tagged = sessions.mapIndexed { index, session ->
            index to sourceTagForPackage(session.originPackage)
        }
        val hevyIndices = tagged.filter { it.second == "[Hevy]" }.map { it.first }
        val fitbitIndices = tagged.filter { it.second == "[Fitbit]" }.map { it.first }.toMutableSet()

        val mergedWindows = mutableListOf<MergedWorkoutWindow>()
        val consumedHevy = mutableSetOf<Int>()

        for (hevyIdx in hevyIndices) {
            val hevy = sessions[hevyIdx]
            var bestFitbitIdx: Int? = null
            var bestRatio = OVERLAP_THRESHOLD

            for (fitbitIdx in fitbitIndices) {
                val fitbit = sessions[fitbitIdx]
                val ratio = overlapRatio(hevy.startTime, hevy.endTime, fitbit.startTime, fitbit.endTime)
                if (ratio > bestRatio) {
                    bestRatio = ratio
                    bestFitbitIdx = fitbitIdx
                }
            }

            if (bestFitbitIdx != null) {
                val fitbit = sessions[bestFitbitIdx]
                fitbitIndices.remove(bestFitbitIdx)
                consumedHevy.add(hevyIdx)

                val durationMins = Duration.between(hevy.startTime, hevy.endTime).toMinutes().coerceAtLeast(0L)
                mergedWindows.add(
                    MergedWorkoutWindow(
                        date = hevy.startTime.atZone(zoneId).toLocalDate(),
                        sourceTag = "[Hevy+Fitbit]",
                        activityLabel = buildActivityLabel(hevy, isHevy = true),
                        startTime = hevy.startTime,
                        endTime = hevy.endTime,
                        metricsWindowStart = minOf(hevy.startTime, fitbit.startTime),
                        metricsWindowEnd = maxOf(hevy.endTime, fitbit.endTime),
                        durationMinutes = durationMins
                    )
                )
            }
        }

        val consumedFitbit = sessions.indices.filter { idx ->
            tagged[idx].second == "[Fitbit]" && idx !in fitbitIndices
        }.toSet()

        var autoWalkCount = 0
        var autoWalkMinutes = 0L

        for (idx in sessions.indices) {
            if (idx in consumedHevy || idx in consumedFitbit) continue

            val session = sessions[idx]
            val sourceTag = tagged[idx].second
            val durationMins = Duration.between(session.startTime, session.endTime).toMinutes().coerceAtLeast(0L)
            val startDate = session.startTime.atZone(zoneId).toLocalDate()

            if (session.isWalking && durationMins < AUTO_WALK_THRESHOLD_MINUTES) {
                if (startDate == yesterday) {
                    autoWalkCount++
                    autoWalkMinutes += durationMins
                }
                continue
            }

            mergedWindows.add(
                MergedWorkoutWindow(
                    date = startDate,
                    sourceTag = sourceTag,
                    activityLabel = buildActivityLabel(session, isHevy = sourceTag == "[Hevy]"),
                    startTime = session.startTime,
                    endTime = session.endTime,
                    metricsWindowStart = session.startTime,
                    metricsWindowEnd = session.endTime,
                    durationMinutes = durationMins
                )
            )
        }

        val sortedWorkouts = mergedWindows.sortedByDescending { it.startTime }
        return sortedWorkouts to AutoWalkSummary(sessionCount = autoWalkCount, totalMinutes = autoWalkMinutes)
    }
}
