package com.everlinbr.anchorly.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.everlinbr.anchorly.AnchorlyApplication

class AppViewModelFactory(
    private val application: AnchorlyApplication,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val container = application.container
        return when {
            modelClass.isAssignableFrom(FocusTimerViewModel::class.java) ->
                FocusTimerViewModel(application, container.focusSessions)
            modelClass.isAssignableFrom(UsageDashboardViewModel::class.java) ->
                UsageDashboardViewModel(container.usageStats, container.installedApps)
            modelClass.isAssignableFrom(BlockRulesViewModel::class.java) ->
                BlockRulesViewModel(
                    rules = container.blockRules,
                    sessions = container.focusSessions,
                    installedApps = container.installedApps,
                    context = application,
                )
            else -> throw IllegalArgumentException("Unknown ViewModel type: ${modelClass.name}")
        } as T
    }
}
