package com.everlinbr.anchorly.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.everlinbr.anchorly.AnchorlyApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val app = context.applicationContext as AnchorlyApplication
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.focusSessions.onDeviceBootCompleted(
                    bootCount = SystemBootInfo.currentBootCount(context),
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
