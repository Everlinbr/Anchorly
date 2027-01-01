package com.everlinbr.anchorly.domain

import com.everlinbr.anchorly.data.model.FocusSession
import com.everlinbr.anchorly.data.model.SessionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionCalculationsTest {
    @Test
    fun elapsedTimeUsesMonotonicClockAndIgnoresWallClockChanges() {
        val elapsed = SessionCalculations.elapsedMillis(
            plannedDurationMs = 25 * 60_000L,
            persistedElapsedMs = 0L,
            runStartedElapsedRealtimeMs = 1_000L,
            nowElapsedRealtimeMs = 91_000L,
            isRunning = true,
            sessionBootCount = 4,
            currentBootCount = 4,
        )

        assertEquals(90_000L, elapsed)
    }

    @Test
    fun rebootUsesLastPersistedElapsedTimeUntilSessionIsResumed() {
        val remaining = SessionCalculations.remainingMillis(
            plannedDurationMs = 1_500_000L,
            persistedElapsedMs = 300_000L,
            runStartedElapsedRealtimeMs = 900_000L,
            nowElapsedRealtimeMs = 10L,
            isRunning = true,
            sessionBootCount = 4,
            currentBootCount = 5,
        )

        assertEquals(1_200_000L, remaining)
    }

    @Test
    fun completedFocusTotalsExcludeBreaksAndActiveSessions() {
        val total = SessionCalculations.totalCompletedFocusMillis(
            listOf(
                session(SessionType.FOCUS, 600_000L, endTime = 1_700_000_000_000L),
                session(SessionType.BREAK, 300_000L, endTime = 1_700_000_300_000L),
                session(SessionType.FOCUS, 120_000L, endTime = null),
            ),
        )

        assertEquals(600_000L, total)
    }

    @Test
    fun elapsedTimeIsClampedToPlannedDuration() {
        val elapsed = SessionCalculations.elapsedMillis(
            plannedDurationMs = 60_000L,
            persistedElapsedMs = 55_000L,
            runStartedElapsedRealtimeMs = 100L,
            nowElapsedRealtimeMs = 20_100L,
            isRunning = true,
            sessionBootCount = 1,
            currentBootCount = 1,
        )

        assertEquals(60_000L, elapsed)
    }

    @Test
    fun endTimestampDoesNotMoveBeforeElapsedDurationWhenWallClockMovesBack() {
        assertEquals(
            1_045_000L,
            SessionCalculations.endTimeUtcMillis(
                startTimeUtcMs = 1_000_000L,
                wallClockNowUtcMs = 900_000L,
                elapsedMillis = 45_000L,
            ),
        )
    }

    @Test
    fun emergencyExitDelayUsesMonotonicTimeAndRestartsAfterBoot() {
        assertEquals(
            15_000L,
            StrictSessionCalculations.emergencyExitRemainingMillis(
                requestedAtElapsedRealtimeMs = 10_000L,
                requestBootCount = 8,
                nowElapsedRealtimeMs = 55_000L,
                currentBootCount = 8,
            ),
        )
        assertEquals(
            StrictSessionCalculations.EMERGENCY_EXIT_DELAY_MS,
            StrictSessionCalculations.emergencyExitRemainingMillis(
                requestedAtElapsedRealtimeMs = 10_000L,
                requestBootCount = 8,
                nowElapsedRealtimeMs = 1_000L,
                currentBootCount = 9,
            ),
        )
    }

    private fun session(type: SessionType, elapsed: Long, endTime: Long?) = FocusSession(
        id = "test-$type-$elapsed",
        startTime = 1_700_000_000_000L,
        endTime = endTime,
        sessionType = type,
        plannedDurationMs = elapsed,
        elapsedDurationMs = elapsed,
        runStartedElapsedRealtimeMs = null,
        bootCount = 1,
        isRunning = false,
        strictMode = false,
        emergencyExitRequestedElapsedRealtimeMs = null,
        emergencyExitBootCount = null,
    )
}

class LimitCalculationsTest {
    @Test
    fun limitIsReachedAtThresholdButNotBeforeIt() {
        assertFalse(LimitCalculations.isReached(59_999L, 1))
        assertTrue(LimitCalculations.isReached(60_000L, 1))
    }

    @Test
    fun missingOrNonPositiveLimitIsUnlimited() {
        assertFalse(LimitCalculations.isReached(Long.MAX_VALUE, null))
        assertFalse(LimitCalculations.isReached(Long.MAX_VALUE, 0))
        assertEquals(null, LimitCalculations.remainingMillis(4_000L, null))
    }

    @Test
    fun remainingLimitNeverGoesNegative() {
        assertEquals(0L, LimitCalculations.remainingMillis(120_000L, 1))
        assertEquals(30_000L, LimitCalculations.remainingMillis(30_000L, 1))
    }
}
