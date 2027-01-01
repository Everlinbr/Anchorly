package com.everlinbr.anchorly.data.model

data class InstalledApp(
    val packageName: String,
    val displayName: String,
    val isSystemApp: Boolean,
    val isProtected: Boolean,
)

data class AppUsage(
    val packageName: String,
    val foregroundMillis: Long,
    val displayName: String = packageName,
)
