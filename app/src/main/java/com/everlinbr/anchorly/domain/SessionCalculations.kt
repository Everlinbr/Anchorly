package com.everlinbr.anchorly.domain

import com.everlinbr.anchorly.data.model.FocusSession
import com.everlinbr.anchorly.data.model.SessionType

object SessionCalculations {
    fun elapsedMillis(
        plannedDurationMs: Long,
        persistedElapsedMs: Long,
        runStartedElapsedRealtimeMs: Long?,
        nowElapsedRealtimeMs: Long,
        isRunning: Boolean,
        sessionBootCount: Int,
        currentBootCount: Int,
    ): Long {
        val currentRun = if (
            isRunning &&
            sessionBootCount == currentBootCount &&
            runStartedElapsedRealtimeMs != null
        ) {
            (nowElapsedRealtimeMs - runStartedElapsedRealtimeMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return (persistedElapsedMs + currentRun).coerceIn(0L, plannedDurationMs)
    }

    fun remainingMillis(
        plannedDurationMs: Long,
        persistedElapsedMs: Long,
        runStartedElapsedRealtimeMs: Long?,
        nowElapsedRealtimeMs: Long,
        isRunning: Boolean,
        sessionBootCount: Int,
        currentBootCount: Int,
    ): Long = plannedDurationMs - elapsedMillis(
        plannedDurationMs = plannedDurationMs,
        persistedElapsedMs = persistedElapsedMs,
        runStartedElapsedRealtimeMs = runStartedElapsedRealtimeMs,
        nowElapsedRealtimeMs = nowElapsedRealtimeMs,
        isRunning = isRunning,
        sessionBootCount = sessionBootCount,
        currentBootCount = currentBootCount,
    )

    fun totalCompletedFocusMillis(sessions: Iterable<FocusSession>): Long =
        sessions.asSequence()
            .filter { it.sessionType == SessionType.FOCUS && it.endTime != null }
            .sumOf { it.elapsedDurationMs.coerceAtLeast(0L) }

    fun endTimeUtcMillis(startTimeUtcMs: Long, wallClockNowUtcMs: Long, elapsedMillis: Long): Long =
        maxOf(wallClockNowUtcMs, startTimeUtcMs + elapsedMillis.coerceAtLeast(0L))
}

object LimitCalculations {
    fun isReached(usedMillis: Long, limitMinutes: Int?): Boolean {
        if (limitMinutes == null || limitMinutes <= 0) return false
        return usedMillis >= limitMinutes.toLong() * 60_000L
    }

    fun remainingMillis(usedMillis: Long, limitMinutes: Int?): Long? {
        if (limitMinutes == null || limitMinutes <= 0) return null
        return (limitMinutes.toLong() * 60_000L - usedMillis).coerceAtLeast(0L)
    }
}

object StrictSessionCalculations {
    const val EMERGENCY_EXIT_DELAY_MS = 60_000L

    fun emergencyExitRemainingMillis(
        requestedAtElapsedRealtimeMs: Long?,
        requestBootCount: Int?,
        nowElapsedRealtimeMs: Long,
        currentBootCount: Int,
    ): Long {
        val requestedAt = requestedAtElapsedRealtimeMs ?: return EMERGENCY_EXIT_DELAY_MS
        if (requestBootCount != currentBootCount) return EMERGENCY_EXIT_DELAY_MS
        return (EMERGENCY_EXIT_DELAY_MS - (nowElapsedRealtimeMs - requestedAt).coerceAtLeast(0L))
            .coerceAtLeast(0L)
    }
}
