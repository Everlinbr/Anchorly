package com.everlinbr.anchorly.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Intent
import android.os.SystemClock
import com.everlinbr.anchorly.AnchorlyApplication
import com.everlinbr.anchorly.ui.BlockActivity
import com.everlinbr.anchorly.data.model.BlockRule
import com.everlinbr.anchorly.domain.LimitCalculations
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class FocusAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @Volatile private var rules: List<BlockRule> = emptyList()
    private val lastInspectionAt = ConcurrentHashMap<String, Long>()
    private var lastLaunchedPackage: String? = null
    private var lastBlockScreenAt = 0L
    private var currentForegroundPackage: String? = null
    private var dailyLimitJob: Job? = null

    private val app by lazy { application as AnchorlyApplication }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceScope.launch {
            app.container.blockRules.observeRules().collect { storedRules ->
                rules = storedRules
                currentForegroundPackage?.let { packageName ->
                    if (!app.container.installedApps.isProtectedPackage(packageName)) {
                        val rule = storedRules.firstOrNull { stored -> stored.packageName == packageName }
                        if (rule?.isBlocked == true) {
                            showBlockScreen(packageName, rule.displayName, BlockReason.APP_BLOCKED)
                        } else {
                            startDailyLimitMonitor(packageName)
                        }
                    }
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val packageName = event.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            currentForegroundPackage = packageName
            dailyLimitJob?.cancel()
        }
        if (packageName == this.packageName) {
            return
        }
        if (app.container.installedApps.isProtectedPackage(packageName)) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            startDailyLimitMonitor(packageName)
        }
        val now = SystemClock.elapsedRealtime()
        val lastCheck = lastInspectionAt[packageName] ?: 0L
        if (now - lastCheck < INSPECTION_THROTTLE_MS) return
        lastInspectionAt[packageName] = now

        val appRule = rules.firstOrNull { it.packageName == packageName }
        if (appRule?.isBlocked == true) {
            showBlockScreen(packageName, appRule.displayName, BlockReason.APP_BLOCKED)
            return
        }

        val eventType = event.eventType
        serviceScope.launch {
            if (appRule?.dailyLimitMinutes != null) {
                val usedMillis = withContext(Dispatchers.IO) {
                    app.container.usageStats.usageMillisToday(packageName)
                }
                if (LimitCalculations.isReached(usedMillis, appRule.dailyLimitMinutes)) {
                    showBlockScreen(packageName, appRule.displayName, BlockReason.DAILY_LIMIT)
                    return@launch
                }
            }
            if (eventType !in SHORT_FEED_EVENT_TYPES) return@launch
            val content = readVisibleContent(packageName) ?: return@launch
            val feed = ShortsReelsRules.detect(packageName, content.labels, content.viewIds) ?: return@launch
            val reason = when (feed) {
                ShortVideoFeed.YOUTUBE_SHORTS -> BlockReason.YOUTUBE_SHORTS
                ShortVideoFeed.INSTAGRAM_REELS -> BlockReason.INSTAGRAM_REELS
            }
            showBlockScreen(
                packageName,
                appRule?.displayName ?: app.container.installedApps.displayNameForPackage(packageName),
                reason,
            )
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        dailyLimitJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startDailyLimitMonitor(packageName: String) {
        val rule = rules.firstOrNull { it.packageName == packageName } ?: return
        val limit = rule.dailyLimitMinutes ?: return
        dailyLimitJob = serviceScope.launch {
            while (currentForegroundPackage == packageName) {
                val usedMillis = withContext(Dispatchers.IO) {
                    app.container.usageStats.usageMillisToday(packageName)
                }
                if (
                    currentForegroundPackage == packageName &&
                    LimitCalculations.isReached(usedMillis, limit)
                ) {
                    showBlockScreen(packageName, rule.displayName, BlockReason.DAILY_LIMIT)
                    return@launch
                }
                kotlinx.coroutines.delay(DAILY_LIMIT_CHECK_INTERVAL_MS)
            }
        }
    }

    private fun readVisibleContent(expectedPackage: String): VisibleContent? {
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString() != expectedPackage) {
            root.recycle()
            return null
        }
        val labels = mutableListOf<String>()
        val viewIds = mutableListOf<String>()
        val pending = ArrayDeque<AccessibilityNodeInfo>()
        pending.add(root)
        var visited = 0
        try {
            while (pending.isNotEmpty() && visited < MAX_ACCESSIBILITY_NODES) {
                val node = pending.removeFirst()
                try {
                    visited++
                    node.text?.toString()?.takeIf(String::isNotBlank)?.let(labels::add)
                    node.contentDescription?.toString()?.takeIf(String::isNotBlank)?.let(labels::add)
                    node.viewIdResourceName?.let(viewIds::add)
                    for (index in 0 until node.childCount) {
                        node.getChild(index)?.let(pending::addLast)
                    }
                } finally {
                    node.recycle()
                }
            }
        } finally {
            while (pending.isNotEmpty()) pending.removeFirst().recycle()
        }
        return VisibleContent(labels, viewIds)
    }

    private fun showBlockScreen(packageName: String, displayName: String, reason: BlockReason) {
        val now = SystemClock.elapsedRealtime()
        if (lastLaunchedPackage == packageName && now - lastBlockScreenAt < BLOCK_SCREEN_COOLDOWN_MS) return
        lastLaunchedPackage = packageName
        lastBlockScreenAt = now
        val intent = Intent(this, BlockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(BlockActivity.EXTRA_APP_NAME, displayName)
            putExtra(BlockActivity.EXTRA_REASON, reason.name)
        }
        startActivity(intent)
    }

    private data class VisibleContent(
        val labels: List<String>,
        val viewIds: List<String>,
    )

    companion object {
        private const val INSPECTION_THROTTLE_MS = 700L
        private const val BLOCK_SCREEN_COOLDOWN_MS = 1_500L
        private const val DAILY_LIMIT_CHECK_INTERVAL_MS = 5_000L
        private const val MAX_ACCESSIBILITY_NODES = 300
        private val SHORT_FEED_EVENT_TYPES = setOf(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED,
        )
    }
}

enum class BlockReason {
    APP_BLOCKED,
    DAILY_LIMIT,
    YOUTUBE_SHORTS,
    INSTAGRAM_REELS,
}
