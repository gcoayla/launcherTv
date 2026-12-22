package com.auratv.launcher.safety

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock

/**
 * Tracks consecutive rapid startup crashes so Aura TV automatically enters Safe Recovery Mode
 * rather than ever entering a crash loop on a TV.
 */
object CrashRecoveryStore {
    private const val PREFS_NAME = "aura_tv_safety"
    private const val KEY_CRASH_COUNT = "rapid_crash_count"
    private const val KEY_LAST_START_ELAPSED_MS = "last_start_elapsed_ms"
    private const val KEY_LAST_ERROR = "last_error_summary"
    private const val RAPID_CRASH_WINDOW_MS = 6_000L

    fun recordLaunchStart(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_START_ELAPSED_MS, SystemClock.elapsedRealtime())
            .apply()
    }

    @SuppressLint("ApplySharedPref")
    fun recordUncaughtException(context: Context, throwable: Throwable) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastStart = prefs.getLong(KEY_LAST_START_ELAPSED_MS, -1L)
        val now = SystemClock.elapsedRealtime()
        val elapsed = if (lastStart > 0L && now >= lastStart) now - lastStart else Long.MAX_VALUE
        val previousCount = prefs.getInt(KEY_CRASH_COUNT, 0)
        val nextCount = if (elapsed in 0..RAPID_CRASH_WINDOW_MS) previousCount + 1 else 1
        val summary = "${throwable::class.java.simpleName}: ${throwable.message.orEmpty().take(120)}"
        prefs.edit()
            .putInt(KEY_CRASH_COUNT, nextCount)
            .putString(KEY_LAST_ERROR, summary)
            .commit() // Synchronous commit before process dies
    }

    fun markHealthySession(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_CRASH_COUNT, 0) > 0) {
            prefs.edit()
                .putInt(KEY_CRASH_COUNT, 0)
                .remove(KEY_LAST_ERROR)
                .apply()
        }
    }

    fun isSafeRecoveryTriggered(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_CRASH_COUNT, 0) >= 2
    }

    fun lastErrorSummary(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_ERROR, null)
    }
}
