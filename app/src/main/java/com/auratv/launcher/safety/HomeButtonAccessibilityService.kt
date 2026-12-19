package com.auratv.launcher.safety

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.auratv.launcher.MainActivity

/**
 * Optional, 100% non-destructive Home launcher & TV sleep helper.
 * Disabled by default until the user explicitly turns it on in Android TV Accessibility Settings.
 *
 * 1. On Android TV, the OS consumes KEYCODE_HOME before key events reach Accessibility Services and
 *    routes Home to the stock privileged launcher. Listening for TYPE_WINDOW_STATE_CHANGED on known
 *    stock TV launcher packages lets Aura TV seamlessly take over Home WITHOUT disabling or touching
 *    any system package. Turning this service off immediately restores the stock TV home screen.
 * 2. When enabled on Android 9+ (API 28+), Aura TV's Sleep Timer can also call
 *    GLOBAL_ACTION_LOCK_SCREEN to power off / put the TV to sleep cleanly without root.
 */
class HomeButtonAccessibilityService : AccessibilityService() {

    private var lastRedirectElapsedMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (activeInstance === this) activeInstance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (CrashRecoveryStore.isSafeRecoveryTriggered(this)) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return

        if (pkg in STOCK_TV_LAUNCHERS) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastRedirectElapsedMs < REDIRECT_DEBOUNCE_MS) return
            lastRedirectElapsedMs = now

            runCatching {
                val launchHome = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_RETURN_HOME, true)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
                }
                startActivity(launchHome)
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    companion object {
        private const val REDIRECT_DEBOUNCE_MS = 450L

        @Volatile
        private var activeInstance: HomeButtonAccessibilityService? = null

        fun isConnected(): Boolean = activeInstance != null

        fun performTvSleep(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val svc = activeInstance ?: return false
            return runCatching {
                svc.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }.getOrDefault(false)
        }

        val STOCK_TV_LAUNCHERS: Set<String> = setOf(
            "com.google.android.tvlauncher",
            "com.google.android.apps.tv.launcherx",
            "com.google.android.leanbacklauncher",
            "com.android.tv.launcher",
            "com.tcl.home",
            "com.tcl.cyberui",
            "com.xiaomi.mitv.tvlauncher",
            "com.miui.tv.launcher",
            "com.sony.dtv.homelauncher",
            "com.hisense.tv.launcher",
            "com.amazon.tv.launcher",
        )
    }
}
