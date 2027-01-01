package com.everlinbr.anchorly.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everlinbr.anchorly.data.model.AppUsage
import com.everlinbr.anchorly.data.repository.InstalledAppsRepository
import com.everlinbr.anchorly.data.repository.UsageStatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class UsageDashboardState(
    val hasUsageAccess: Boolean = false,
    val isLoading: Boolean = false,
    val usages: List<AppUsage> = emptyList(),
    val error: String? = null,
)

class UsageDashboardViewModel(
    private val repository: UsageStatsRepository,
    private val installedApps: InstalledAppsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(UsageDashboardState())
    val state: StateFlow<UsageDashboardState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val access = repository.hasUsageAccess()
            _state.value = _state.value.copy(hasUsageAccess = access, isLoading = access, error = null)
            if (!access) {
                _state.value = _state.value.copy(usages = emptyList(), isLoading = false)
                return@launch
            }
            try {
                _state.value = _state.value.copy(
                    usages = withContext(Dispatchers.IO) {
                        repository.queryTodayUsage().map { usage ->
                            usage.copy(displayName = installedApps.displayNameForPackage(usage.packageName))
                        }
                    },
                    isLoading = false,
                )
            } catch (failure: SecurityException) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = "Android denied Usage Access: ${failure.message}",
                )
            } catch (failure: IllegalStateException) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = "Usage statistics are temporarily unavailable: ${failure.message}",
                )
            }
        }
    }
}
