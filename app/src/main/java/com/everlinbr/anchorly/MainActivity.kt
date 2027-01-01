package com.everlinbr.anchorly

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.everlinbr.anchorly.ui.AnchorlyApp
import com.everlinbr.anchorly.ui.viewmodel.AppViewModelFactory
import com.everlinbr.anchorly.ui.viewmodel.BlockRulesViewModel
import com.everlinbr.anchorly.ui.viewmodel.FocusTimerViewModel
import com.everlinbr.anchorly.ui.viewmodel.UsageDashboardViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val application = application as AnchorlyApplication
            val factory = remember(application) { AppViewModelFactory(application) }
            val timerViewModel: FocusTimerViewModel = viewModel(factory = factory)
            val usageViewModel: UsageDashboardViewModel = viewModel(factory = factory)
            val blockRulesViewModel: BlockRulesViewModel = viewModel(factory = factory)
            val lifecycleOwner = LocalLifecycleOwner.current
            var notificationsGranted by remember {
                mutableStateOf(
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED,
                )
            }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            usageViewModel.refresh()
                            blockRulesViewModel.refreshApps()
                            blockRulesViewModel.refreshPermissions()
                            notificationsGranted =
                                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                        }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { granted ->
                notificationsGranted = granted
            }

            AnchorlyApp(
                timerViewModel = timerViewModel,
                usageViewModel = usageViewModel,
                blockRulesViewModel = blockRulesViewModel,
                notificationsGranted = notificationsGranted,
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }
    }
}
