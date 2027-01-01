package com.everlinbr.anchorly.data.repository

import com.everlinbr.anchorly.data.model.AppUsage
import com.everlinbr.anchorly.data.model.InstalledApp

interface UsageStatsRepository {
    fun hasUsageAccess(): Boolean
    suspend fun queryTodayUsage(): List<AppUsage>
    suspend fun usageMillisToday(packageName: String): Long
}

interface InstalledAppsRepository {
    fun listUserApps(): List<InstalledApp>
    fun isProtectedPackage(packageName: String): Boolean
    fun displayNameForPackage(packageName: String): String
}
