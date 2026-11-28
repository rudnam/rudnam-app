package com.rudnam.app.feature.wakeping.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class WorkoutProcessorTest {

    @Test
    fun `merges overlapping Hevy and Fitbit sessions and separates auto-walks`() {
        val yesterday = LocalDate.of(2026, 11, 27)
        val sessions = listOf(
            // Hevy strength session: 07:00 - 08:00
            RawExerciseSession(
                startTime = Instant.parse("2026-11-27T07:00:00Z"),
                endTime = Instant.parse("2026-11-27T08:00:00Z"),
                isWalking = false,
                exerciseTypeName = "Strength Training",
                title = "Upper Push",
                notes = "Bench + OHP\nFelt strong",
                originPackage = "com.hevy"
            ),
            // Overlapping Fitbit workout: 07:02 - 07:58 (>90% overlap)
            RawExerciseSession(
                startTime = Instant.parse("2026-11-27T07:02:00Z"),
                endTime = Instant.parse("2026-11-27T07:58:00Z"),
                isWalking = false,
                exerciseTypeName = "Weightlifting",
                title = null,
                notes = null,
                originPackage = "com.fitbit.FitbitMobile"
            ),
            // Yesterday short auto-walk (12 min < 25 min)
            RawExerciseSession(
                startTime = Instant.parse("2026-11-27T12:10:00Z"),
                endTime = Instant.parse("2026-11-27T12:22:00Z"),
                isWalking = true,
                exerciseTypeName = "Walking",
                title = null,
                notes = null,
                originPackage = "com.fitbit.FitbitMobile"
            ),
            // Yesterday short auto-walk (22 min < 25 min)
            RawExerciseSession(
                startTime = Instant.parse("2026-11-27T18:00:00Z"),
                endTime = Instant.parse("2026-11-27T18:22:00Z"),
                isWalking = true,
                exerciseTypeName = "Walking",
                title = null,
                notes = null,
                originPackage = "com.fitbit.FitbitMobile"
            ),
            // Deliberate walk >= 25 min from 3 days ago
            RawExerciseSession(
                startTime = Instant.parse("2026-11-25T16:00:00Z"),
                endTime = Instant.parse("2026-11-25T16:35:00Z"),
                isWalking = true,
                exerciseTypeName = "Walking",
                title = null,
                notes = null,
                originPackage = "com.fitbit.FitbitMobile"
            )
        )

        val (workouts, autoWalks) = WorkoutProcessor.processSessions(sessions, yesterday, ZoneOffset.UTC)

        assertEquals(2, workouts.size)
        assertEquals("[Hevy+Fitbit]", workouts[0].sourceTag)
        assertEquals("Upper Push — Bench + OHP", workouts[0].activityLabel)
        assertEquals(60L, workouts[0].durationMinutes)

        assertEquals("[Fitbit]", workouts[1].sourceTag)
        assertEquals("Walking", workouts[1].activityLabel)
        assertEquals(35L, workouts[1].durationMinutes)

        assertEquals(2, autoWalks.sessionCount)
        assertEquals(34L, autoWalks.totalMinutes)
    }
}
