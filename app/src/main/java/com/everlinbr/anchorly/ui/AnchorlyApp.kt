package com.everlinbr.anchorly.ui

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.everlinbr.anchorly.data.model.SessionType
import com.everlinbr.anchorly.ui.viewmodel.BlockRulesViewModel
import com.everlinbr.anchorly.ui.viewmodel.FocusTimerUiState
import com.everlinbr.anchorly.ui.viewmodel.FocusTimerViewModel
import com.everlinbr.anchorly.ui.viewmodel.UsageDashboardViewModel
import java.util.Locale

private val Moss = Color(0xFF557360)
private val Ink = Color(0xFF24332D)
private val MutedInk = Color(0xFF738078)
private val Canvas = Color(0xFFF6F5EF)
private val PaleMoss = Color(0xFFE2E9DF)

private enum class AppTab(val label: String, val marker: String) {
    FOCUS("Focus", "01"),
    DAY("Screen time", "02"),
    APPS("Apps", "03"),
}

@Composable
fun AnchorlyApp(
    timerViewModel: FocusTimerViewModel,
    usageViewModel: UsageDashboardViewModel,
    blockRulesViewModel: BlockRulesViewModel,
    notificationsGranted: Boolean,
    onRequestNotifications: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.FOCUS) }
    val timerState by timerViewModel.uiState.collectAsState()
    val usageState by usageViewModel.state.collectAsState()
    val blockRulesState by blockRulesViewModel.uiState.collectAsState()
    val context = LocalContext.current

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Moss,
            onPrimary = Color.White,
            secondary = PaleMoss,
            background = Canvas,
            surface = Color.White,
            onSurface = Ink,
            onBackground = Ink,
        ),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            containerColor = Canvas,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Text(tab.marker, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            when (selectedTab) {
                AppTab.FOCUS -> FocusScreen(
                    state = timerState,
                    viewModel = timerViewModel,
                    notificationsGranted = notificationsGranted,
                    onRequestNotifications = onRequestNotifications,
                    modifier = Modifier.padding(innerPadding),
                )
                AppTab.DAY -> UsageScreen(
                    viewModel = usageViewModel,
                    modifier = Modifier.padding(innerPadding),
                )
                AppTab.APPS -> AppRulesScreen(
                    viewModel = blockRulesViewModel,
                    usageAccessGranted = usageState.hasUsageAccess,
                    modifier = Modifier.padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun FocusScreen(
    state: FocusTimerUiState,
    viewModel: FocusTimerViewModel,
    notificationsGranted: Boolean,
    onRequestNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandHeader()
        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "Make room\nfor what matters.",
            color = Ink,
            fontSize = 34.sp,
            lineHeight = 39.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-1).sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "A quieter rhythm, kept on this device.",
            color = MutedInk,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(22.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val active = state.activeSession
                Text(
                    text = when (active?.sessionType ?: state.selectedType) {
                        SessionType.FOCUS -> "FOCUS SESSION"
                        SessionType.BREAK -> "REST BREAK"
                    },
                    color = Moss,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = formatTimer(state.remainingMillis),
                    color = Ink,
                    fontSize = 54.sp,
                    lineHeight = 60.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.5).sp,
                )
                Text(
                    text = if (active == null) {
                        if (state.selectedType == SessionType.FOCUS) "25 minutes of focus" else "5 minutes to reset"
                    } else if (active.isRunning) {
                        "Timer continues while you’re away"
                    } else {
                        "Paused. Your saved time is preserved."
                    },
                    color = MutedInk,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                if (active == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = state.selectedType == SessionType.FOCUS,
                            onClick = { viewModel.selectType(SessionType.FOCUS) },
                            label = { Text("Focus · 25 min") },
                        )
                        FilterChip(
                            selected = state.selectedType == SessionType.BREAK,
                            onClick = { viewModel.selectType(SessionType.BREAK) },
                            label = { Text("Break · 5 min") },
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strict session", fontWeight = FontWeight.Medium)
                            Text(
                                "No early end or block-list edits",
                                color = MutedInk,
                                fontSize = 12.sp,
                            )
                        }
                        Switch(
                            checked = state.strictModeEnabled,
                            onCheckedChange = viewModel::setStrictMode,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = viewModel::startSelectedSession,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.isBusy) "Starting…" else "Begin session")
                    }
                } else {
                    if (active.strictMode) {
                        Text(
                            text = "Strict mode keeps this session and your app list locked.",
                            color = MutedInk,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (active.emergencyExitRequestedElapsedRealtimeMs == null) {
                            TextButton(onClick = viewModel::requestEmergencyExit) {
                                Text("Request delayed emergency exit")
                            }
                        } else {
                            Button(
                                onClick = viewModel::completeEmergencyExit,
                                enabled = state.emergencyExitRemainingMillis == 0L,
                            ) {
                                Text(
                                    if (state.emergencyExitRemainingMillis == 0L) {
                                        "End session"
                                    } else {
                                        "Emergency exit in ${formatTimer(state.emergencyExitRemainingMillis)}"
                                    },
                                )
                            }
                        }
                    } else if (active.isRunning) {
                        TextButton(onClick = viewModel::stopSession) {
                            Text("End session")
                        }
                    } else {
                        Button(onClick = viewModel::resumeActiveSession, enabled = !state.isBusy) {
                            Text("Resume saved session")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Completed focus", color = MutedInk, fontSize = 12.sp)
                    Text(
                        formatTotal(state.totalCompletedFocusMillis),
                        color = Ink,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text("Breaks excluded", color = Moss, fontSize = 11.sp)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
            Spacer(modifier = Modifier.height(12.dp))
            PermissionNotice(
                title = "Timer notifications",
                explanation = "Allow notifications so Android can keep the active timer visible while you use other apps. Anchorly only uses them for your focus and break timer.",
                action = "Allow notifications",
                onAction = onRequestNotifications,
            )
        }
        state.error?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "OFFLINE BY DESIGN",
            color = Moss,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.8.sp,
        )
    }
}

@Composable
private fun UsageScreen(
    viewModel: UsageDashboardViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        BrandHeader()
        Spacer(modifier = Modifier.height(18.dp))
        Text("Your screen time", style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text("Today, on this device", color = MutedInk, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(14.dp))
        PermissionNotice(
            title = if (state.hasUsageAccess) "Usage access is on" else "Screen-time access",
            explanation = "Android’s Usage Access lets Anchorly read app foreground time to build this dashboard and enforce daily limits. Usage stays on this device.",
            action = if (state.hasUsageAccess) "Review access" else "Open Usage Access settings",
            onAction = {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (state.hasUsageAccess) {
            val totalMillis = state.usages.sumOf { it.foregroundMillis }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Total app time", color = MutedInk)
                Text(formatTotal(totalMillis), fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = viewModel::refresh) {
                Text(if (state.isLoading) "Refreshing…" else "Refresh")
            }
            if (state.isLoading && state.usages.isEmpty()) {
                Text("Reading today’s usage…", color = MutedInk, modifier = Modifier.padding(12.dp))
            } else if (state.usages.isEmpty()) {
                Text("No app usage recorded yet today.", color = MutedInk, modifier = Modifier.padding(12.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.usages, key = { it.packageName }) { usage ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(usage.displayName, fontWeight = FontWeight.Medium)
                                    Text(usage.packageName, color = MutedInk, fontSize = 10.sp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(formatUsage(usage.foregroundMillis), color = Moss)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRulesScreen(
    viewModel: BlockRulesViewModel,
    usageAccessGranted: Boolean,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        BrandHeader()
        Spacer(modifier = Modifier.height(18.dp))
        Text("Choose your boundaries", style = MaterialTheme.typography.headlineSmall, color = Ink)
        Text("App blocks and per-day limits", color = MutedInk, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(12.dp))
        PermissionNotice(
            title = if (state.accessibilityServiceEnabled) "App blocking is enabled" else "Accessibility for app blocking",
            explanation = "Anchorly checks the foreground app and visible labels on-device to enforce app and short-video blocks. It does not save or send screen text. Calls, emergency features, and Settings are always excluded.",
            action = if (state.accessibilityServiceEnabled) "Review Accessibility settings" else "Open Accessibility settings",
            onAction = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
        )
        Spacer(modifier = Modifier.height(8.dp))
        PermissionNotice(
            title = if (usageAccessGranted) "Usage access is on" else "Daily limits need Usage Access",
            explanation = "Usage Access lets Anchorly measure the selected app’s foreground time today, entirely on this device.",
            action = if (usageAccessGranted) "Review Usage Access" else "Open Usage Access settings",
            onAction = {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            },
        )
        if (state.strictListLocked) {
            Text(
                "Strict mode is active. The block list cannot be changed until the session ends.",
                color = Moss,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        if (state.isLoading) {
            Text("Finding launchable apps…", color = MutedInk, modifier = Modifier.padding(12.dp))
        } else if (state.apps.isEmpty()) {
            Text("No eligible user apps were found.", color = MutedInk, modifier = Modifier.padding(12.dp))
        } else {
            Text(
                "System apps, phone and emergency apps, and Settings are not listed.",
                color = MutedInk,
                fontSize = 11.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.apps, key = { it.app.packageName }) { selected ->
                    AppRuleCard(
                        appName = selected.app.displayName,
                        rule = selected.rule,
                        enabled = !state.strictListLocked,
                        usageAccessGranted = usageAccessGranted,
                        onBlockedChange = { viewModel.setBlocked(selected.app, it) },
                        onLimitSave = { viewModel.setDailyLimit(selected.app, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRuleCard(
    appName: String,
    rule: com.everlinbr.anchorly.data.model.BlockRule?,
    enabled: Boolean,
    usageAccessGranted: Boolean,
    onBlockedChange: (Boolean) -> Unit,
    onLimitSave: (Int?) -> Unit,
) {
    var limitInput by remember(appName, rule?.dailyLimitMinutes) {
        mutableStateOf(rule?.dailyLimitMinutes?.toString().orEmpty())
    }
    val canEditLimit = enabled && (usageAccessGranted || rule?.dailyLimitMinutes != null)
    val canSaveLimit = enabled && (
        usageAccessGranted || (rule?.dailyLimitMinutes != null && limitInput.isBlank())
    )
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(appName, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Switch(
                    checked = rule?.isBlocked == true,
                    onCheckedChange = onBlockedChange,
                    enabled = enabled,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { value -> limitInput = value.filter(Char::isDigit).take(4) },
                    modifier = Modifier.weight(1f),
                    label = { Text("Daily limit (minutes)") },
                    placeholder = { Text("No limit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = canEditLimit,
                )
                TextButton(
                    onClick = {
                        onLimitSave(if (limitInput.isBlank()) null else limitInput.toIntOrNull() ?: 0)
                    },
                    enabled = canSaveLimit,
                ) {
                    Text("Save")
                }
            }
            Text(
                if (usageAccessGranted) {
                    "Leave blank for no daily limit."
                } else {
                    "Enable Usage Access before setting a daily limit. You can clear a saved limit here."
                },
                color = MutedInk,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun PermissionNotice(
    title: String,
    explanation: String,
    action: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(modifier = Modifier.height(4.dp))
            Text(explanation, color = MutedInk, fontSize = 12.sp, lineHeight = 17.sp)
            TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) {
                Text(action)
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            modifier = Modifier.size(32.dp),
            shape = CircleShape,
            color = Moss,
        ) {
            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                Text("a", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            "anchorly",
            modifier = Modifier.padding(start = 9.dp),
            color = Ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
        )
    }
}

private fun formatTimer(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L) + 999L) / 1_000L
    return String.format(Locale.ROOT, "%02d:%02d", totalSeconds / 60L, totalSeconds % 60L)
}

private fun formatTotal(milliseconds: Long): String {
    val totalMinutes = milliseconds.coerceAtLeast(0L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0) "$hours hr $minutes min" else "$minutes min"
}

private fun formatUsage(milliseconds: Long): String {
    val totalMinutes = (milliseconds + 59_999L) / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) "$hours hr $minutes min" else "$minutes min"
}
