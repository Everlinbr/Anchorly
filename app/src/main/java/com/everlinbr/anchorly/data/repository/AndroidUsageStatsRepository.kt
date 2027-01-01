package com.everlinbr.anchorly.data.repository

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import com.everlinbr.anchorly.data.model.AppUsage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

class AndroidUsageStatsRepository(
    private val context: Context,
) : UsageStatsRepository {
    override fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        return appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }

    override suspend fun queryTodayUsage(): List<AppUsage> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val startOfDay = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val manager = context.getSystemService(UsageStatsManager::class.java)
        manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now)
            .asSequence()
            .filter { it.totalTimeInForeground > 0L }
            .map { AppUsage(it.packageName, it.totalTimeInForeground) }
            .groupBy(AppUsage::packageName)
            .map { (packageName, records) ->
                AppUsage(packageName, records.sumOf(AppUsage::foregroundMillis))
            }
            .sortedByDescending(AppUsage::foregroundMillis)
    }

    override suspend fun usageMillisToday(packageName: String): Long =
        queryTodayUsage().firstOrNull { it.packageName == packageName }?.foregroundMillis ?: 0L
}
