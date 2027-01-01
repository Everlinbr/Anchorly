package com.everlinbr.anchorly.data.repository

import androidx.room.withTransaction
import com.everlinbr.anchorly.data.local.AnchorlyDatabase
import com.everlinbr.anchorly.data.local.entity.FocusSessionEntity
import com.everlinbr.anchorly.data.local.entity.toModel
import com.everlinbr.anchorly.data.model.FocusSession
import com.everlinbr.anchorly.data.model.SessionType
import com.everlinbr.anchorly.domain.SessionCalculations
import com.everlinbr.anchorly.domain.StrictSessionCalculations
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class RoomFocusSessionRepository(
    private val database: AnchorlyDatabase,
) : FocusSessionRepository {
    private val dao = database.focusSessionDao()

    override fun observeSessions(): Flow<List<FocusSession>> =
        dao.observeAll().map { sessions -> sessions.map(FocusSessionEntity::toModel) }

    override fun observeActiveSession(): Flow<FocusSession?> =
        dao.observeActive().map { it?.toModel() }

    override suspend fun getActiveSession(): FocusSession? = dao.getActive()?.toModel()

    override suspend fun startSession(
        type: SessionType,
        plannedDurationMs: Long,
        strictMode: Boolean,
        nowUtcMs: Long,
        nowElapsedRealtimeMs: Long,
        bootCount: Int,
    ): FocusSession {
        require(plannedDurationMs > 0) { "Session duration must be positive." }
        return database.withTransaction {
            check(dao.getActive() == null) { "A session is already active." }
            val session = FocusSessionEntity(
                id = UUID.randomUUID().toString(),
                startTime = nowUtcMs,
                endTime = null,
                synced = false,
                sessionType = type,
                plannedDurationMs = plannedDurationMs,
                elapsedDurationMs = 0L,
                runStartedElapsedRealtimeMs = nowElapsedRealtimeMs,
                bootCount = bootCount,
                isRunning = true,
                strictMode = strictMode,
                emergencyExitRequestedElapsedRealtimeMs = null,
                emergencyExitBootCount = null,
            )
            dao.insert(session)
            session.toModel()
        }
    }

    override suspend fun resumeSession(
        id: String,
        nowElapsedRealtimeMs: Long,
        bootCount: Int,
    ): FocusSession? = database.withTransaction {
        val session = dao.getById(id) ?: return@withTransaction null
        if (session.endTime != null) return@withTransaction null
        val resumed = session.copy(
            runStartedElapsedRealtimeMs = nowElapsedRealtimeMs,
            bootCount = bootCount,
            isRunning = true,
            emergencyExitRequestedElapsedRealtimeMs = null,
            emergencyExitBootCount = null,
        )
        dao.update(resumed)
        resumed.toModel()
    }

    override suspend fun pauseSession(
        id: String,
        nowElapsedRealtimeMs: Long,
        bootCount: Int,
    ): FocusSession? = database.withTransaction {
        val session = dao.getById(id) ?: return@withTransaction null
        if (session.endTime != null || !session.isRunning) return@withTransaction session.toModel()
        val elapsed = SessionCalculations.elapsedMillis(
            plannedDurationMs = session.plannedDurationMs,
            persistedElapsedMs = session.elapsedDurationMs,
            runStartedElapsedRealtimeMs = session.runStartedElapsedRealtimeMs,
            nowElapsedRealtimeMs = nowElapsedRealtimeMs,
            isRunning = true,
            sessionBootCount = session.bootCount,
            currentBootCount = bootCount,
        )
        val paused = session.copy(
            elapsedDurationMs = elapsed,
            runStartedElapsedRealtimeMs = null,
            bootCount = bootCount,
            isRunning = false,
        )
        dao.update(paused)
        paused.toModel()
    }

    override suspend fun checkpointActiveSession(nowElapsedRealtimeMs: Long, bootCount: Int) {
        database.withTransaction {
            val session = dao.getActive() ?: return@withTransaction
            if (!session.isRunning) return@withTransaction
            if (session.bootCount != bootCount) {
                dao.update(session.copy(isRunning = false, runStartedElapsedRealtimeMs = null, bootCount = bootCount))
                return@withTransaction
            }
            val elapsed = SessionCalculations.elapsedMillis(
                plannedDurationMs = session.plannedDurationMs,
                persistedElapsedMs = session.elapsedDurationMs,
                runStartedElapsedRealtimeMs = session.runStartedElapsedRealtimeMs,
                nowElapsedRealtimeMs = nowElapsedRealtimeMs,
                isRunning = true,
                sessionBootCount = session.bootCount,
                currentBootCount = bootCount,
            )
            dao.update(
                session.copy(
                    elapsedDurationMs = elapsed,
                    runStartedElapsedRealtimeMs = nowElapsedRealtimeMs,
                ),
            )
        }
    }

    override suspend fun finishSession(
        id: String,
        nowUtcMs: Long,
        nowElapsedRealtimeMs: Long,
        bootCount: Int,
        emergencyExit: Boolean,
    ): Boolean = database.withTransaction {
        val session = dao.getById(id) ?: return@withTransaction false
        if (session.endTime != null) return@withTransaction false
        val elapsed = SessionCalculations.elapsedMillis(
            plannedDurationMs = session.plannedDurationMs,
            persistedElapsedMs = session.elapsedDurationMs,
            runStartedElapsedRealtimeMs = session.runStartedElapsedRealtimeMs,
            nowElapsedRealtimeMs = nowElapsedRealtimeMs,
            isRunning = session.isRunning,
            sessionBootCount = session.bootCount,
            currentBootCount = bootCount,
        )
        if (session.strictMode && elapsed < session.plannedDurationMs) {
            if (!emergencyExit) return@withTransaction false
            if (
                StrictSessionCalculations.emergencyExitRemainingMillis(
                    requestedAtElapsedRealtimeMs = session.emergencyExitRequestedElapsedRealtimeMs,
                    requestBootCount = session.emergencyExitBootCount,
                    nowElapsedRealtimeMs = nowElapsedRealtimeMs,
                    currentBootCount = bootCount,
                ) > 0L
            ) {
                return@withTransaction false
            }
        }
        dao.update(
            session.copy(
                endTime = SessionCalculations.endTimeUtcMillis(
                    startTimeUtcMs = session.startTime,
                    wallClockNowUtcMs = nowUtcMs,
                    elapsedMillis = elapsed,
                ),
                elapsedDurationMs = elapsed,
                runStartedElapsedRealtimeMs = null,
                isRunning = false,
            ),
        )
        true
    }

    override suspend fun requestEmergencyExit(id: String, nowElapsedRealtimeMs: Long, bootCount: Int) {
        database.withTransaction {
            val session = dao.getById(id) ?: return@withTransaction
            if (session.endTime != null || !session.strictMode) return@withTransaction
            if (
                session.emergencyExitBootCount == bootCount &&
                session.emergencyExitRequestedElapsedRealtimeMs != null
            ) {
                return@withTransaction
            }
            dao.update(
                session.copy(
                    emergencyExitRequestedElapsedRealtimeMs = nowElapsedRealtimeMs,
                    emergencyExitBootCount = bootCount,
                ),
            )
        }
    }

    override suspend fun emergencyExitRemainingMs(
        id: String,
        nowElapsedRealtimeMs: Long,
        bootCount: Int,
    ): Long {
        val session = dao.getById(id) ?: return StrictSessionCalculations.EMERGENCY_EXIT_DELAY_MS
        return StrictSessionCalculations.emergencyExitRemainingMillis(
            requestedAtElapsedRealtimeMs = session.emergencyExitRequestedElapsedRealtimeMs,
            requestBootCount = session.emergencyExitBootCount,
            nowElapsedRealtimeMs = nowElapsedRealtimeMs,
            currentBootCount = bootCount,
        )
    }

    override suspend fun recoverAfterBoot(nowElapsedRealtimeMs: Long, bootCount: Int) {
        database.withTransaction {
            val session = dao.getActive() ?: return@withTransaction
            val elapsedClockReset = session.runStartedElapsedRealtimeMs?.let {
                nowElapsedRealtimeMs < it
            } == true
            if (session.bootCount == bootCount && !elapsedClockReset) return@withTransaction
            dao.update(
                session.copy(
                    isRunning = false,
                    runStartedElapsedRealtimeMs = null,
                    bootCount = bootCount,
                    emergencyExitRequestedElapsedRealtimeMs = null,
                    emergencyExitBootCount = null,
                ),
            )
        }
    }

    override suspend fun onDeviceBootCompleted(bootCount: Int) {
        database.withTransaction {
            val session = dao.getActive() ?: return@withTransaction
            dao.update(
                session.copy(
                    isRunning = false,
                    runStartedElapsedRealtimeMs = null,
                    bootCount = bootCount,
                    emergencyExitRequestedElapsedRealtimeMs = null,
                    emergencyExitBootCount = null,
                ),
            )
        }
    }

}
