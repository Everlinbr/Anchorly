package com.everlinbr.anchorly.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.everlinbr.anchorly.data.local.entity.BlockedAppEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_app_rules ORDER BY displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_app_rules")
    suspend fun getAll(): List<BlockedAppEntity>

    @Query("SELECT * FROM blocked_app_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun get(packageName: String): BlockedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: BlockedAppEntity)

    @Query("DELETE FROM blocked_app_rules WHERE packageName = :packageName")
    suspend fun delete(packageName: String)
}
