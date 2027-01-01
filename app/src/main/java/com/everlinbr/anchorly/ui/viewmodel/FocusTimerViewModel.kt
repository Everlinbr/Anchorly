package com.everlinbr.anchorly.ui.viewmodel

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everlinbr.anchorly.data.model.FocusSession
import com.everlinbr.anchorly.data.model.SessionType
import com.everlinbr.anchorly.data.repository.FocusSessionRepository
import com.everlinbr.anchorly.domain.SessionCalculations
import com.everlinbr.anchorly.domain.StrictSessionCalculations
import com.everlinbr.anchorly.platform.SystemBootInfo
import com.everlinbr.anchorly.service.FocusTimerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FocusTimerUiState(
    val activeSession: FocusSession? = null,
    val remainingMillis: Long = 25 * 60_000L,
    val emergencyExitRemainingMillis: Long = 0L,
    val selectedType: SessionType = SessionType.FOCUS,
    val strictModeEnabled: Boolean = false,
    val totalCompletedFocusMillis: Long = 0L,
    val isBusy: Boolean = false,
    val error: String? = null,
)

class FocusTimerViewModel(
    private val context: Context,
    private val sessions: FocusSessionRepository,
) : ViewModel() {
    private val selectedType = kotlinx.coroutines.flow.MutableStateFlow(SessionType.FOCUS)
    private val strictMode = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val isBusy = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val error = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    private val tick = flow {
        while (true) {
            emit(TimerTick(SystemClock.elapsedRealtime(), SystemBootInfo.currentBootCount(context)))
            delay(1_000L)
        }
    }

    private val timerData = combine(
        sessions.observeActiveSession(),
        sessions.observeSessions(),
        tick,
    ) { active, allSessions, clock ->
        val remaining = active?.let {
            SessionCalculations.remainingMillis(
                plannedDurationMs = it.plannedDurationMs,
                persistedElapsedMs = it.elapsedDurationMs,
                runStartedElapsedRealtimeMs = it.runStartedElapsedRealtimeMs,
                nowElapsedRealtimeMs = clock.elapsedRealtimeMs,
                isRunning = it.isRunning,
                sessionBootCount = it.bootCount,
                currentBootCount = clock.bootCount,
            )
        } ?: defaultDuration(selectedType.value)
        val emergencyRemaining = active
            ?.takeIf { it.strictMode && it.endTime == null }
            ?.let { session ->
                StrictSessionCalculations.emergencyExitRemainingMillis(
                    requestedAtElapsedRealtimeMs = session.emergencyExitRequestedElapsedRealtimeMs,
                    requestBootCount = session.emergencyExitBootCount,
                    nowElapsedRealtimeMs = clock.elapsedRealtimeMs,
                    currentBootCount = clock.bootCount,
                )
            } ?: 0L
        FocusTimerUiState(
            activeSession = active,
            remainingMillis = remaining,
            emergencyExitRemainingMillis = emergencyRemaining,
            totalCompletedFocusMillis = SessionCalculations.totalCompletedFocusMillis(allSessions),
        )
    }

    private val configuration = combine(selectedType, strictMode) { type, strict -> type to strict }

    val uiState = combine(timerData, configuration, isBusy, error) { timer, config, busy, message ->
        timer.copy(
            selectedType = config.first,
            strictModeEnabled = config.second,
            isBusy = busy,
            error = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), FocusTimerUiState())

    init {
        viewModelScope.launch {
            val nowElapsed = SystemClock.elapsedRealtime()
            val bootCount = SystemBootInfo.currentBootCount(context)
            sessions.recoverAfterBoot(nowElapsed, bootCount)
            val active = sessions.getActiveSession()
            if (active?.isRunning == true) startService(active.id)
        }
    }

    fun selectType(type: SessionType) {
        if (uiState.value.activeSession == null) selectedType.value = type
        error.value = null
    }

    fun setStrictMode(enabled: Boolean) {
        if (uiState.value.activeSession == null) strictMode.value = enabled
    }

    fun startSelectedSession() {
        viewModelScope.launch {
            isBusy.value = true
            error.value = null
            try {
                val nowElapsed = SystemClock.elapsedRealtime()
                val session = sessions.startSession(
                    type = selectedType.value,
                    plannedDurationMs = defaultDuration(selectedType.value),
                    strictMode = strictMode.value,
                    nowUtcMs = System.currentTimeMillis(),
                    nowElapsedRealtimeMs = nowElapsed,
                    bootCount = SystemBootInfo.currentBootCount(context),
                )
                startService(session.id)
            } catch (failure: IllegalStateException) {
                error.value = failure.message ?: "Could not start the session."
            } finally {
                isBusy.value = false
            }
        }
    }

    fun resumeActiveSession() {
        viewModelScope.launch {
            isBusy.value = true
            error.value = null
            try {
                val session = sessions.resumeSession(
                    id = uiState.value.activeSession?.id ?: return@launch,
                    nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                    bootCount = SystemBootInfo.currentBootCount(context),
                ) ?: return@launch
                startService(session.id)
            } catch (failure: IllegalStateException) {
                error.value = failure.message ?: "Could not resume the session."
            } finally {
                isBusy.value = false
            }
        }
    }

    fun stopSession() {
        viewModelScope.launch {
            val session = uiState.value.activeSession ?: return@launch
            isBusy.value = true
            error.value = null
            try {
                val stopped = sessions.finishSession(
                    id = session.id,
                    nowUtcMs = System.currentTimeMillis(),
                    nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                    bootCount = SystemBootInfo.currentBootCount(context),
                )
                if (stopped) {
                    context.stopService(android.content.Intent(context, FocusTimerService::class.java))
                } else {
                    error.value = "Strict mode does not allow ending this session early."
                }
            } catch (failure: IllegalStateException) {
                error.value = failure.message ?: "Could not end the session."
            } finally {
                isBusy.value = false
            }
        }
    }

    fun requestEmergencyExit() {
        val session = uiState.value.activeSession ?: return
        viewModelScope.launch {
            sessions.requestEmergencyExit(
                id = session.id,
                nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                bootCount = SystemBootInfo.currentBootCount(context),
            )
        }
    }

    fun completeEmergencyExit() {
        viewModelScope.launch {
            val session = uiState.value.activeSession ?: return@launch
            val completed = sessions.finishSession(
                id = session.id,
                nowUtcMs = System.currentTimeMillis(),
                nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                bootCount = SystemBootInfo.currentBootCount(context),
                emergencyExit = true,
            )
            if (completed) {
                context.stopService(android.content.Intent(context, FocusTimerService::class.java))
            } else {
                error.value = "The emergency exit delay has not finished yet."
            }
        }
    }

    fun clearError() {
        error.value = null
    }

    private fun startService(sessionId: String) {
        try {
            FocusTimerService.start(context, sessionId)
        } catch (failure: SecurityException) {
            pauseAfterServiceFailure(sessionId)
            error.value = "Android did not allow the timer foreground service to start: ${failure.message}"
        } catch (failure: IllegalStateException) {
            pauseAfterServiceFailure(sessionId)
            error.value = "The timer service could not start while the app was in this state: ${failure.message}"
        }
    }

    private fun pauseAfterServiceFailure(sessionId: String) {
        viewModelScope.launch {
            sessions.pauseSession(
                id = sessionId,
                nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                bootCount = SystemBootInfo.currentBootCount(context),
            )
        }
    }

    private fun defaultDuration(type: SessionType): Long = when (type) {
        SessionType.FOCUS -> FOCUS_DURATION_MS
        SessionType.BREAK -> BREAK_DURATION_MS
    }

    private data class TimerTick(
        val elapsedRealtimeMs: Long,
        val bootCount: Int,
    )

    companion object {
        const val FOCUS_DURATION_MS = 25 * 60_000L
        const val BREAK_DURATION_MS = 5 * 60_000L
    }
}
