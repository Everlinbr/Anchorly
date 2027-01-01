package com.everlinbr.anchorly.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.everlinbr.anchorly.data.local.dao.BlockedAppDao
import com.everlinbr.anchorly.data.local.dao.FocusSessionDao
import com.everlinbr.anchorly.data.local.entity.BlockedAppEntity
import com.everlinbr.anchorly.data.local.entity.FocusSessionEntity
import com.everlinbr.anchorly.data.model.SessionType

class SessionTypeConverters {
    @TypeConverter
    fun fromSessionType(value: SessionType): String = value.name

    @TypeConverter
    fun toSessionType(value: String): SessionType = SessionType.valueOf(value)
}

@Database(
    entities = [FocusSessionEntity::class, BlockedAppEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(SessionTypeConverters::class)
abstract class AnchorlyDatabase : RoomDatabase() {
    abstract fun focusSessionDao(): FocusSessionDao
    abstract fun blockedAppDao(): BlockedAppDao

    companion object {
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `blocked_app_rules` (
                        `packageName` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `isBlocked` INTEGER NOT NULL,
                        `dailyLimitMinutes` INTEGER,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}
