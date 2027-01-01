package com.everlinbr.anchorly.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everlinbr.anchorly.data.model.BlockRule
import com.everlinbr.anchorly.data.model.InstalledApp
import com.everlinbr.anchorly.data.repository.BlockListLockedException
import com.everlinbr.anchorly.data.repository.BlockRulesRepository
import com.everlinbr.anchorly.data.repository.FocusSessionRepository
import com.everlinbr.anchorly.data.repository.InstalledAppsRepository
import com.everlinbr.anchorly.platform.PermissionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SelectableApp(
    val app: InstalledApp,
    val rule: BlockRule?,
)

data class BlockRulesUiState(
    val apps: List<SelectableApp> = emptyList(),
    val strictListLocked: Boolean = false,
    val accessibilityServiceEnabled: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
)

class BlockRulesViewModel(
    private val rules: BlockRulesRepository,
    private val sessions: FocusSessionRepository,
    private val installedApps: InstalledAppsRepository,
    private val context: Context,
) : ViewModel() {
    private val apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val loading = MutableStateFlow(true)
    private val error = MutableStateFlow<String?>(null)
    private val accessibilityEnabled = MutableStateFlow(false)

    private val permissionAndLoading = combine(loading, error, accessibilityEnabled) { isLoading, message, enabled ->
        Triple(isLoading, message, enabled)
    }

    val uiState = combine(
        apps,
        rules.observeRules(),
        sessions.observeActiveSession(),
        permissionAndLoading,
    ) { installed, storedRules, activeSession, status ->
        val byPackage = storedRules.associateBy(BlockRule::packageName)
        BlockRulesUiState(
            apps = installed.map { SelectableApp(it, byPackage[it.packageName]) },
            strictListLocked = activeSession?.strictMode == true,
            accessibilityServiceEnabled = status.third,
            isLoading = status.first,
            error = status.second,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), BlockRulesUiState())

    init {
        refreshApps()
        refreshPermissions()
    }

    fun refreshPermissions() {
        accessibilityEnabled.value = PermissionStatus.accessibilityServiceEnabled(context)
    }

    fun refreshApps() {
        viewModelScope.launch {
            loading.value = true
            error.value = null
            try {
                apps.value = withContext(Dispatchers.IO) { installedApps.listUserApps() }
            } catch (failure: SecurityException) {
                error.value = "Android did not allow listing launcher apps: ${failure.message}"
            } finally {
                loading.value = false
            }
        }
    }

    fun setBlocked(app: InstalledApp, blocked: Boolean) {
        save(app, currentRule(app).copy(isBlocked = blocked))
    }

    fun setDailyLimit(app: InstalledApp, minutes: Int?) {
        save(app, currentRule(app).copy(dailyLimitMinutes = minutes))
    }

    fun clearError() {
        error.value = null
    }

    private fun currentRule(app: InstalledApp): BlockRule =
        uiState.value.apps.firstOrNull { it.app.packageName == app.packageName }?.rule
            ?: BlockRule(
                packageName = app.packageName,
                displayName = app.displayName,
                isBlocked = false,
                dailyLimitMinutes = null,
            )

    private fun save(app: InstalledApp, rule: BlockRule) {
        if (uiState.value.strictListLocked) {
            error.value = "The block list is locked until the strict session ends."
            return
        }
        viewModelScope.launch {
            error.value = null
            try {
                rules.saveRule(rule.copy(displayName = app.displayName))
            } catch (failure: BlockListLockedException) {
                error.value = failure.message
            } catch (failure: IllegalArgumentException) {
                error.value = failure.message
            }
        }
    }
}
