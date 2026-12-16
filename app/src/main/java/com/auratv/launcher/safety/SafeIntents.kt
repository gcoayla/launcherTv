package com.auratv.launcher.safety

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.tv.TvContract
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.auratv.launcher.model.AppItem
import com.auratv.launcher.model.WatchNextItem

data class NetworkStatus(
    val isConnected: Boolean,
    val transportLabel: String,
)

enum class SleepPowerResult {
    POWERED_OFF_VIA_ACCESSIBILITY,
    FALLBACK_AMBIENT_MODE,
    FAILED,
}

object SafeIntents {

    fun launchApp(context: Context, app: AppItem): Result<Unit> {
        val pm = context.packageManager

        val candidates = buildList {
            // 1. Prefer Leanback TV launch intent
            pm.getLeanbackLaunchIntentForPackage(app.packageName)?.let { add(it) }
            // 2. Standard launch intent
            pm.getLaunchIntentForPackage(app.packageName)?.let { add(it) }
            // 3. Explicit resolved activity fallback
            if (app.activityName.isNotBlank()) {
                add(
                    Intent(Intent.ACTION_MAIN).apply {
                        component = ComponentName(app.packageName, app.activityName)
                    }
                )
            }
        }

        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val launched = runCatching {
                context.startActivity(intent)
            }
            if (launched.isSuccess) {
                return Result.success(Unit)
            }
        }

        return Result.failure(IllegalStateException("Could not open ${app.label}"))
    }

    fun openSystemSettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_SETTINGS),
            Intent().setClassName("com.android.tv.settings", "com.android.tv.settings.MainSettings"),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open System Settings")
    }

    fun openNetworkSettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_WIFI_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open Network Settings")
    }

    fun openBluetoothSettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            Intent("android.settings.ADD_ACCESSORY"),
            Intent(Settings.ACTION_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open Bluetooth Settings")
    }

    fun openDisplaySettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SOUND_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open Display & Sound Settings")
    }

    fun startAmbientScreensaver(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Intent.ACTION_MAIN).setClassName("com.android.systemui", "com.android.systemui.Somnambulator"),
            Intent(Settings.ACTION_DREAM_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not start Ambient Screensaver")
    }

    fun powerOffOrSleepTv(context: Context): SleepPowerResult {
        if (HomeButtonAccessibilityService.performTvSleep()) {
            return SleepPowerResult.POWERED_OFF_VIA_ACCESSIBILITY
        }
        val ambientRes = startAmbientScreensaver(context)
        return if (ambientRes.isSuccess) {
            SleepPowerResult.FALLBACK_AMBIENT_MODE
        } else {
            SleepPowerResult.FAILED
        }
    }

    fun openScreensaverSettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_DREAM_SETTINGS),
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open Screensaver Settings")
    }

    fun openNotificationListenerSettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open Notification Access Settings")
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        return runCatching {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return@runCatching false
            enabled.contains(context.packageName, ignoreCase = true)
        }.getOrDefault(false)
    }

    fun launchWatchNextItem(context: Context, item: WatchNextItem): Result<Unit> {
        val intentUri = item.intentUri
        if (!intentUri.isNullOrBlank()) {
            val parsed = runCatching {
                Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.getOrNull()
            if (parsed != null) {
                val res = runCatching { context.startActivity(parsed) }
                if (res.isSuccess) return Result.success(Unit)
            }
        }
        if (item.packageName.isNotBlank()) {
            val pm = context.packageManager
            val fallback = pm.getLeanbackLaunchIntentForPackage(item.packageName)
                ?: pm.getLaunchIntentForPackage(item.packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val res = runCatching { context.startActivity(fallback) }
                if (res.isSuccess) return Result.success(Unit)
            }
        }
        return Result.failure(IllegalStateException("Could not resume ${item.title}"))
    }

    fun launchPackage(context: Context, packageName: String): Result<Unit> {
        if (packageName.isBlank()) return Result.failure(IllegalStateException("No target app"))
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return Result.failure(IllegalStateException("App not launchable"))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }
    }

    fun openAccessibilitySettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open Accessibility Settings")
    }

    fun openHomeSettings(context: Context): Result<Unit> {
        val candidates = listOf(
            Intent(Settings.ACTION_HOME_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        return tryStartFirst(context, candidates, "Could not open Default Home Settings")
    }

    fun openAppInfo(context: Context, packageName: String): Result<Unit> {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        return tryStartFirst(context, listOf(intent), "Could not open App Info")
    }

    fun requestUninstall(context: Context, packageName: String): Result<Unit> {
        val candidates = listOf(
            Intent(Intent.ACTION_DELETE).apply {
                data = Uri.fromParts("package", packageName, null)
            },
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            },
        )
        return tryStartFirst(context, candidates, "Could not launch uninstall dialog")
    }

    fun openTvInput(context: Context, inputId: String): Result<Unit> {
        val passthroughUri = runCatching {
            TvContract.buildChannelUriForPassthroughInput(inputId)
        }.getOrNull()
        val candidates = buildList {
            if (passthroughUri != null) {
                add(Intent(Intent.ACTION_VIEW, passthroughUri))
            }
            add(Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI))
        }
        return tryStartFirst(context, candidates, "TV input switching is not supported on this device")
    }

    fun isDefaultHomeLauncher(context: Context): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName == context.packageName
        }.getOrDefault(false)
    }

    fun isAccessibilityHomeHandlerEnabled(context: Context): Boolean {
        return runCatching {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return@runCatching false
            enabledServices.contains(context.packageName, ignoreCase = true)
        }.getOrDefault(false)
    }

    fun getNetworkStatus(context: Context): NetworkStatus {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching NetworkStatus(false, "Offline")
            val active = cm.activeNetwork ?: return@runCatching NetworkStatus(false, "Offline")
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching NetworkStatus(false, "Offline")
            val hasNet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if (!hasNet) return@runCatching NetworkStatus(false, "Offline")
            val transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                else -> "Online"
            }
            NetworkStatus(true, transport)
        }.getOrDefault(NetworkStatus(false, "Offline"))
    }

    private fun tryStartFirst(
        context: Context,
        intents: List<Intent>,
        fallbackError: String,
    ): Result<Unit> {
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val result = runCatching { context.startActivity(intent) }
            if (result.isSuccess) return Result.success(Unit)
        }
        return Result.failure(IllegalStateException(fallbackError))
    }
}
