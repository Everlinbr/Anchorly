package com.everlinbr.anchorly.platform

import android.content.Context
import android.provider.Settings

object SystemBootInfo {
    fun currentBootCount(context: Context): Int =
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.BOOT_COUNT,
            0,
        )
}
