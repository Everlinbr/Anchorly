package com.everlinbr.anchorly.data.repository

import com.everlinbr.anchorly.data.model.FocusSession
import com.everlinbr.anchorly.data.model.SessionType
import kotlinx.coroutines.flow.Flow

interface FocusSessionRepository {
    fun observeSessions(): Flow<List<FocusSession>>
    fun observeActiveSession(): Flow<FocusSession?>
    suspend fun getActiveSession(): FocusSession?
    suspend fun startSession(
        type: SessionType,
        plannedDurationMs: Long,
        strictMode: Boolean,
        nowUtcMs: Long,
        nowElapsedRealtimeMs: Long,
        bootCount: Int,
    ): FocusSession

    suspend fun resumeSession(id: String, nowElapsedRealtimeMs: Long, bootCount: Int): FocusSession?
    suspend fun pauseSession(id: String, nowElapsedRealtimeMs: Long, bootCount: Int): FocusSession?
    suspend fun checkpointActiveSession(nowElapsedRealtimeMs: Long, bootCount: Int)
    suspend fun finishSession(
        id: String,
        nowUtcMs: Long,
        nowElapsedRealtimeMs: Long,
        bootCount: Int,
        emergencyExit: Boolean = false,
    ): Boolean

    suspend fun requestEmergencyExit(id: String, nowElapsedRealtimeMs: Long, bootCount: Int)
    suspend fun emergencyExitRemainingMs(id: String, nowElapsedRealtimeMs: Long, bootCount: Int): Long
    suspend fun recoverAfterBoot(nowElapsedRealtimeMs: Long, bootCount: Int)
    suspend fun onDeviceBootCompleted(bootCount: Int)
}

interface BlockRulesRepository {
    fun observeRules(): Flow<List<com.everlinbr.anchorly.data.model.BlockRule>>
    suspend fun getRules(): List<com.everlinbr.anchorly.data.model.BlockRule>
    suspend fun saveRule(rule: com.everlinbr.anchorly.data.model.BlockRule)
    suspend fun deleteRule(packageName: String)
}

class BlockListLockedException : IllegalStateException("The block list is locked by the active strict session.")
