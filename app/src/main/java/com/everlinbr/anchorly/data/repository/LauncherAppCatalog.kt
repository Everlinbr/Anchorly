package com.everlinbr.anchorly.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.telecom.TelecomManager
import com.everlinbr.anchorly.data.model.InstalledApp
import java.util.concurrent.ConcurrentHashMap

class LauncherAppCatalog(
    private val context: Context,
) : InstalledAppsRepository {
    private val packageManager = context.packageManager
    private val protected = lazy(::computeProtectedPackages)
    private val protectedByPackage = ConcurrentHashMap<String, Boolean>()

    override fun listUserApps(): List<InstalledApp> {
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val launchers = packageManager.queryIntentActivities(launchIntent, 0)
        val protectedPackages = protected.value
        return launchers
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull { it.toInstalledApp(protectedPackages) }
            .filter { !it.isSystemApp && !it.isProtected && it.packageName != context.packageName }
            .sortedBy(InstalledApp::displayName)
    }

    override fun isProtectedPackage(packageName: String): Boolean =
        protectedByPackage.computeIfAbsent(packageName) {
            if (packageName in protected.value) return@computeIfAbsent true
            try {
                val flags = packageManager.getApplicationInfo(packageName, 0).flags
                flags and (
                    android.content.pm.ApplicationInfo.FLAG_SYSTEM or
                        android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                    ) != 0
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }

    override fun displayNameForPackage(packageName: String): String =
        try {
            packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }

    private fun computeProtectedPackages(): Set<String> = buildSet {
        add("com.android.settings")
        add("com.android.systemui")
        add("com.android.phone")
        add("com.android.server.telecom")
        add("com.android.emergency")
        add("com.google.android.dialer")
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
        resolvePackage(Intent(Intent.ACTION_DIAL))?.let(::add)
        resolvePackage(Intent("android.intent.action.EMERGENCY_DIAL"))?.let(::add)
    }

    private fun resolvePackage(intent: Intent): String? =
        packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName

    @Suppress("DEPRECATION")
    private fun ResolveInfo.toInstalledApp(protected: Set<String>): InstalledApp? {
        val activity = activityInfo ?: return null
        val info = activity.applicationInfo ?: return null
        val packageName = activity.packageName
        return InstalledApp(
            packageName = packageName,
            displayName = loadLabel(packageManager).toString(),
            isSystemApp = info.flags and (
                android.content.pm.ApplicationInfo.FLAG_SYSTEM or
                    android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
                ) != 0,
            isProtected = packageName in protected,
        )
    }
}
