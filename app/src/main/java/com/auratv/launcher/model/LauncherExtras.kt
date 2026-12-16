package com.auratv.launcher.model

import android.view.KeyEvent
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

enum class DayPeriod(val id: String, val label: String, val hourRangeLabel: String) {
    DAY("day", "Day", "06:00–17:59"),
    EVENING("evening", "Evening", "18:00–21:59"),
    NIGHT("night", "Late Night", "22:00–05:59"),
}

object TimeOfDayThemeResolver {
    fun periodForHour(hourOfDay: Int): DayPeriod {
        val h = ((hourOfDay % 24) + 24) % 24
        return when (h) {
            in 6..17 -> DayPeriod.DAY
            in 18..21 -> DayPeriod.EVENING
            else -> DayPeriod.NIGHT
        }
    }

    fun resolveThemeId(config: LauncherConfig, hourOfDay: Int): String {
        if (!config.autoThemeByTimeOfDay) return config.themeId
        return when (periodForHour(hourOfDay)) {
            DayPeriod.DAY -> config.dayThemeId
            DayPeriod.EVENING -> config.eveningThemeId
            DayPeriod.NIGHT -> config.nightThemeId
        }
    }
}

@Serializable
enum class SleepTimerAction(val displayName: String) {
    AMBIENT_MODE("Enter Ambient Mode"),
    POWER_OFF("Power Off TV"),
}

@Immutable
data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingSeconds: Int = 0,
    val totalMinutes: Int = 0,
    val action: SleepTimerAction = SleepTimerAction.AMBIENT_MODE,
) {
    val isFinalWarning: Boolean
        get() = isActive && remainingSeconds in 1..60

    fun formattedCompact(): String {
        if (!isActive || remainingSeconds <= 0) return ""
        if (remainingSeconds < 60) return "${remainingSeconds}s"
        val mins = (remainingSeconds + 59) / 60
        return if (mins >= 60) {
            val h = mins / 60
            val m = mins % 60
            if (m == 0) "${h}h" else "${h}h ${m}m"
        } else {
            "${mins}m"
        }
    }

    fun formattedDetailed(): String {
        if (!isActive || remainingSeconds <= 0) return "Off"
        if (remainingSeconds < 60) return "${remainingSeconds}s left"
        val mins = (remainingSeconds + 59) / 60
        return if (mins >= 60) {
            val h = mins / 60
            val m = mins % 60
            if (m == 0) "${h}h left" else "${h}h ${m}m left"
        } else {
            "$mins min left"
        }
    }
}

enum class RemoteShortcutButton(
    val id: String,
    val keyCode: Int,
    val displayName: String,
) {
    RED("red", KeyEvent.KEYCODE_PROG_RED, "Red Button"),
    GREEN("green", KeyEvent.KEYCODE_PROG_GREEN, "Green Button"),
    YELLOW("yellow", KeyEvent.KEYCODE_PROG_YELLOW, "Yellow Button"),
    BLUE("blue", KeyEvent.KEYCODE_PROG_BLUE, "Blue Button"),
    CHANNEL_UP("ch_up", KeyEvent.KEYCODE_CHANNEL_UP, "Channel Up"),
    CHANNEL_DOWN("ch_down", KeyEvent.KEYCODE_CHANNEL_DOWN, "Channel Down"),
    INFO("info", KeyEvent.KEYCODE_INFO, "Info Button"),
    BOOKMARK("bookmark", KeyEvent.KEYCODE_BOOKMARK, "Favorites / Star Key"),
    MENU("menu", KeyEvent.KEYCODE_MENU, "Menu Button");

    companion object {
        fun fromKeyCode(keyCode: Int): RemoteShortcutButton? = entries.firstOrNull { it.keyCode == keyCode }
        fun byId(id: String): RemoteShortcutButton? = entries.firstOrNull { it.id == id }
    }
}

object RemoteShortcutTokens {
    const val NONE = "none"
    const val APP_OPTIONS = "app_options"
    const val QUICK_CONTROLS = "quick_controls"
    const val CUSTOMIZE = "customize"
    const val SEARCH = "search"
    const val ALL_APPS = "all_apps"
    const val INPUTS = "inputs"
    const val AMBIENT_MODE = "ambient_mode"
    const val SLEEP_TIMER_30M = "sleep_30m"
    const val TOGGLE_OLED_CALM = "toggle_oled_calm"
    const val SYSTEM_SETTINGS = "system_settings"
    const val APP_PREFIX = "app:"

    val builtInActions: List<Pair<String, String>> = listOf(
        NONE to "None",
        APP_OPTIONS to "App Options (Focused Tile)",
        QUICK_CONTROLS to "Living Room Controls",
        CUSTOMIZE to "Customize Launcher",
        SEARCH to "Search Apps",
        ALL_APPS to "All Apps",
        INPUTS to "TV Inputs (HDMI)",
        AMBIENT_MODE to "Start Ambient Mode",
        SLEEP_TIMER_30M to "Sleep Timer (+30m)",
        TOGGLE_OLED_CALM to "Toggle OLED Calm",
        SYSTEM_SETTINGS to "System Settings",
    )

    val defaultBindings: Map<String, String> = mapOf(
        RemoteShortcutButton.RED.id to QUICK_CONTROLS,
        RemoteShortcutButton.GREEN.id to AMBIENT_MODE,
        RemoteShortcutButton.YELLOW.id to SLEEP_TIMER_30M,
        RemoteShortcutButton.BLUE.id to INPUTS,
        RemoteShortcutButton.INFO.id to ALL_APPS,
        RemoteShortcutButton.BOOKMARK.id to CUSTOMIZE,
        RemoteShortcutButton.MENU.id to APP_OPTIONS,
    )

    fun appActionToken(packageName: String): String = "$APP_PREFIX$packageName"

    fun extractAppPackage(token: String?): String? =
        token?.takeIf { it.startsWith(APP_PREFIX) }?.removePrefix(APP_PREFIX)?.takeIf { it.isNotBlank() }

    fun displayLabelFor(
        token: String?,
        appLabelLookup: (String) -> String? = { null },
    ): String {
        if (token.isNullOrBlank() || token == NONE) return "None"
        extractAppPackage(token)?.let { pkg ->
            val appName = appLabelLookup(pkg) ?: pkg
            return "Launch $appName"
        }
        return builtInActions.firstOrNull { it.first == token }?.second ?: "None"
    }
}

@Immutable
data class LocalWallpaperItem(
    val name: String,
    val path: String,
)
