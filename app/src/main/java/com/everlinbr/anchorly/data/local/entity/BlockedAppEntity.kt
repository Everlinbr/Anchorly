package com.everlinbr.anchorly.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.everlinbr.anchorly.data.model.BlockRule

@Entity(tableName = "blocked_app_rules")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val displayName: String,
    val isBlocked: Boolean,
    val dailyLimitMinutes: Int?,
)

fun BlockedAppEntity.toModel() = BlockRule(
    packageName = packageName,
    displayName = displayName,
    isBlocked = isBlocked,
    dailyLimitMinutes = dailyLimitMinutes,
)

fun BlockRule.toEntity() = BlockedAppEntity(
    packageName = packageName,
    displayName = displayName,
    isBlocked = isBlocked,
    dailyLimitMinutes = dailyLimitMinutes,
)
