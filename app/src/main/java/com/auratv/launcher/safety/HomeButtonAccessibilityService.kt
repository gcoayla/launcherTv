package com.auratv.launcher.safety

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.auratv.launcher.MainActivity

/**
 * Optional, 100% non-destructive Home launcher handler.
 * Disabled by default until the user explicitly turns it on in Android TV Accessibility Settings.
 *
 * On Android TV, the OS consumes KEYCODE_HOME before key events reach Accessibility Services and
 * routes Home to the stock privileged launcher. Listening for TYPE_WINDOW_STATE_CHANGED on known
 * stock TV launcher packages lets Aura TV seamlessly take over Home WITHOUT disabling or touching
 * any system package. Turning this service off immediately restores the stock TV home screen.
 */
class HomeButtonAccessibilityService : AccessibilityService() {

    private var lastRedirectElapsedMs: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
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
