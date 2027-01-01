package com.everlinbr.anchorly.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.everlinbr.anchorly.AnchorlyApplication
import com.everlinbr.anchorly.MainActivity
import com.everlinbr.anchorly.R
import com.everlinbr.anchorly.data.model.FocusSession
import com.everlinbr.anchorly.data.model.SessionType
import com.everlinbr.anchorly.domain.SessionCalculations
import com.everlinbr.anchorly.platform.SystemBootInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private val sessions by lazy { (application as AnchorlyApplication).container.focusSessions }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground()
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            runTimer(intent?.getStringExtra(EXTRA_SESSION_ID))
            stopSelf(startId)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        timerJob?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun promoteToForeground() {
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification("Preparing your focus session"),
            serviceType,
        )
    }

    private suspend fun runTimer(requestedSessionId: String?) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val bootCount = SystemBootInfo.currentBootCount(this)
        sessions.recoverAfterBoot(nowElapsed, bootCount)
        val activeSession = sessions.getActiveSession()
        if (activeSession == null || !activeSession.isRunning) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }
        var session: FocusSession = activeSession
        if (requestedSessionId != null && requestedSessionId != session.id) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            return
        }

        var checkpointAtElapsed = nowElapsed
        var notificationAtElapsed = 0L
        while (serviceScope.isActive) {
            val currentElapsed = SystemClock.elapsedRealtime()
            val currentBootCount = SystemBootInfo.currentBootCount(this)
            if (currentBootCount != session.bootCount) {
                sessions.recoverAfterBoot(currentElapsed, currentBootCount)
                stopForeground(STOP_FOREGROUND_REMOVE)
                return
            }

            val elapsed = SessionCalculations.elapsedMillis(
                plannedDurationMs = session.plannedDurationMs,
                persistedElapsedMs = session.elapsedDurationMs,
                runStartedElapsedRealtimeMs = session.runStartedElapsedRealtimeMs,
                nowElapsedRealtimeMs = currentElapsed,
                isRunning = session.isRunning,
                sessionBootCount = session.bootCount,
                currentBootCount = currentBootCount,
            )
            val remaining = session.plannedDurationMs - elapsed
            if (remaining <= 0L) {
                sessions.finishSession(
                    id = session.id,
                    nowUtcMs = System.currentTimeMillis(),
                    nowElapsedRealtimeMs = currentElapsed,
                    bootCount = currentBootCount,
                )
                stopForeground(STOP_FOREGROUND_REMOVE)
                return
            }

            if (currentElapsed - checkpointAtElapsed >= CHECKPOINT_INTERVAL_MS) {
                sessions.checkpointActiveSession(currentElapsed, currentBootCount)
                session = session.copy(
                    elapsedDurationMs = elapsed,
                    runStartedElapsedRealtimeMs = currentElapsed,
                )
                checkpointAtElapsed = currentElapsed
            }
            if (currentElapsed - notificationAtElapsed >= NOTIFICATION_UPDATE_INTERVAL_MS) {
                updateNotification(session, remaining)
                notificationAtElapsed = currentElapsed
            }
            delay(TICK_INTERVAL_MS)
        }
    }

    private fun updateNotification(session: FocusSession, remainingMs: Long) {
        val title = if (session.sessionType == SessionType.FOCUS) "Focus session" else "Break"
        val minutes = (remainingMs + 59_999L) / 60_000L
        val content = "$minutes min remaining"
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(content, title))
    }

    private fun buildNotification(
        content: String,
        title: String = "Anchorly timer",
    ): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus timer",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows the remaining time in an active focus or break session."
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "focus_timer"
        private const val NOTIFICATION_ID = 1001
        private const val TICK_INTERVAL_MS = 1_000L
        private const val CHECKPOINT_INTERVAL_MS = 15_000L
        private const val NOTIFICATION_UPDATE_INTERVAL_MS = 30_000L
        const val EXTRA_SESSION_ID = "com.everlinbr.anchorly.extra.SESSION_ID"

        fun start(context: Context, sessionId: String) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
