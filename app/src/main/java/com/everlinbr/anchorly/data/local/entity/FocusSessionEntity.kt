package com.everlinbr.anchorly.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.everlinbr.anchorly.data.model.FocusSession
import com.everlinbr.anchorly.data.model.SessionType

@Entity(
    tableName = "focus_sessions",
    indices = [Index("startTime")],
)
data class FocusSessionEntity(
    @PrimaryKey val id: String,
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

fun FocusSessionEntity.toModel() = FocusSession(
    id = id,
    startTime = startTime,
    endTime = endTime,
    synced = synced,
    sessionType = sessionType,
    plannedDurationMs = plannedDurationMs,
    elapsedDurationMs = elapsedDurationMs,
    runStartedElapsedRealtimeMs = runStartedElapsedRealtimeMs,
    bootCount = bootCount,
    isRunning = isRunning,
    strictMode = strictMode,
    emergencyExitRequestedElapsedRealtimeMs = emergencyExitRequestedElapsedRealtimeMs,
    emergencyExitBootCount = emergencyExitBootCount,
)

fun FocusSession.toEntity() = FocusSessionEntity(
    id = id,
    startTime = startTime,
    endTime = endTime,
    synced = synced,
    sessionType = sessionType,
    plannedDurationMs = plannedDurationMs,
    elapsedDurationMs = elapsedDurationMs,
    runStartedElapsedRealtimeMs = runStartedElapsedRealtimeMs,
    bootCount = bootCount,
    isRunning = isRunning,
    strictMode = strictMode,
    emergencyExitRequestedElapsedRealtimeMs = emergencyExitRequestedElapsedRealtimeMs,
    emergencyExitBootCount = emergencyExitBootCount,
)
