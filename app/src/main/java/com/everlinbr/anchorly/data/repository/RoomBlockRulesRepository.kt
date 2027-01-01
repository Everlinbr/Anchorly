package com.everlinbr.anchorly.data.repository

import androidx.room.withTransaction
import com.everlinbr.anchorly.data.local.AnchorlyDatabase
import com.everlinbr.anchorly.data.local.entity.toEntity
import com.everlinbr.anchorly.data.local.entity.toModel
import com.everlinbr.anchorly.data.model.BlockRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomBlockRulesRepository(
    private val database: AnchorlyDatabase,
) : BlockRulesRepository {
    private val dao = database.blockedAppDao()

    override fun observeRules(): Flow<List<BlockRule>> =
        dao.observeAll().map { rules -> rules.map { it.toModel() } }

    override suspend fun getRules(): List<BlockRule> = dao.getAll().map { it.toModel() }

    override suspend fun saveRule(rule: BlockRule) {
        require(rule.packageName.isNotBlank()) { "App package name must not be blank." }
        require(rule.dailyLimitMinutes == null || rule.dailyLimitMinutes in 1..1_440) {
            "Daily limit must be between 1 and 1,440 minutes."
        }
        database.withTransaction {
            checkStrictLock()
            dao.upsert(rule.toEntity())
        }
    }

    override suspend fun deleteRule(packageName: String) {
        database.withTransaction {
            checkStrictLock()
            dao.delete(packageName)
        }
    }

    private suspend fun checkStrictLock() {
        val active = database.focusSessionDao().getActive()
        if (active?.strictMode == true) throw BlockListLockedException()
    }
}
