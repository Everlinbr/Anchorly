package com.everlinbr.anchorly.data.model

enum class SessionType {
    FOCUS,
    BREAK,
}

data class FocusSession(
    val id: String,
    // UTC epoch milliseconds; endTime remains null until the session completes.
    val startTime: Long,
    val endTime: Long?,
    val synced: Boolean = false,
    val sessionType: SessionType,
    val plannedDurationMs: Long,
    val elapsedDurationMs: Long,
    val runStartedElapsedRealtimeMs: Long?,
    val bootCount: Int,
    val isRunning: Boolean,
    val strictMode: Boolean,
    val emergencyExitRequestedElapsedRealtimeMs: Long?,
    val emergencyExitBootCount: Int?,
)

data class BlockRule(
    val packageName: String,
    val displayName: String,
    val isBlocked: Boolean,
    val dailyLimitMinutes: Int?,
)
