package com.everlinbr.anchorly.platform

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.everlinbr.anchorly.service.FocusAccessibilityService

object PermissionStatus {
    fun accessibilityServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val expected = ComponentName(context, FocusAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
    }
}
