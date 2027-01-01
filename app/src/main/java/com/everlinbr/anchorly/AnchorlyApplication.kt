package com.everlinbr.anchorly

import android.app.Application
import androidx.room.Room
import com.everlinbr.anchorly.data.local.AnchorlyDatabase
import com.everlinbr.anchorly.data.repository.BlockRulesRepository
import com.everlinbr.anchorly.data.repository.FocusSessionRepository
import com.everlinbr.anchorly.data.repository.InstalledAppsRepository
import com.everlinbr.anchorly.data.repository.RoomBlockRulesRepository
import com.everlinbr.anchorly.data.repository.RoomFocusSessionRepository
import com.everlinbr.anchorly.data.repository.LauncherAppCatalog
import com.everlinbr.anchorly.data.repository.AndroidUsageStatsRepository
import com.everlinbr.anchorly.data.repository.UsageStatsRepository

class AnchorlyApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(
            applicationContext,
            AnchorlyDatabase::class.java,
            "anchorly.db",
        )
            .addMigrations(AnchorlyDatabase.MIGRATION_1_2)
            .build()
        container = AppContainer(
            focusSessions = RoomFocusSessionRepository(database),
            blockRules = RoomBlockRulesRepository(database),
            usageStats = AndroidUsageStatsRepository(applicationContext),
            installedApps = LauncherAppCatalog(applicationContext),
        )
    }
}

class AppContainer(
    val focusSessions: FocusSessionRepository,
    val blockRules: BlockRulesRepository,
    val usageStats: UsageStatsRepository,
    val installedApps: InstalledAppsRepository,
)
