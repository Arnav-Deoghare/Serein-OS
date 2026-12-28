package com.zen.launcher.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TodayStats(val opens: Int = 0, val pauses: Int = 0, val blocked: Int = 0)

/** Settings and today's counts, saved in preferences and readable as Compose state. */
class ZenStore(private val context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("zen_prefs", Context.MODE_PRIVATE)

    init {
        // Version 0.1 dismissed everything except the apps in this list. Blocking is now opt-in,
        // so the old list has no meaning and is dropped rather than inverted.
        prefs.edit().remove("allowed_notif_packages").remove("notification_digest").apply()
    }

    var onboardingDone by mutableStateOf(prefs.getBoolean("onboarding_done", false))
        private set

    /** Apps on the home screen, in display order. */
    var homeApps by mutableStateOf(readHomeApps())
        private set

    var blockedApps by mutableStateOf(readSet("blocked_notif_packages"))
        private set

    var showIcons by mutableStateOf(prefs.getBoolean("show_app_icons", false))
        private set

    var pauseEnabled by mutableStateOf(prefs.getBoolean("intentional_pause", true))
        private set

    /** Choices the user made per app. Anything not listed follows [AppItem.distracting]. */
    private var pauseOn by mutableStateOf(readSet("pause_on"))
    private var pauseOff by mutableStateOf(readSet("pause_off"))

    var clockFormat by mutableStateOf(readClockFormat())
        private set

    var theme by mutableStateOf(readTheme())
        private set

    var customNames by mutableStateOf(readNames())
        private set

    var stats by mutableStateOf(TodayStats())
        private set

    init {
        refreshStats()
    }

    fun finishOnboarding() {
        onboardingDone = true
        // Write the starting apps down, so a later change of default message app does not move them.
        saveHomeApps(homeApps)
        prefs.edit().putBoolean("onboarding_done", true).apply()
    }

    fun saveHomeApps(packages: List<String>) {
        homeApps = packages.distinct()
        prefs.edit()
            .putStringSet("allowed_packages", homeApps.toSet())
            .putString("allowed_package_order", homeApps.joinToString("|"))
            .apply()
    }

    fun setOnHome(packageName: String, onHome: Boolean) =
        saveHomeApps(if (onHome) homeApps + packageName else homeApps - packageName)

    fun setBlocked(packageName: String, blocked: Boolean) {
        blockedApps = if (blocked) blockedApps + packageName else blockedApps - packageName
        prefs.edit().putStringSet("blocked_notif_packages", blockedApps).apply()
    }

    fun saveShowIcons(value: Boolean) {
        showIcons = value
        prefs.edit().putBoolean("show_app_icons", value).apply()
    }

    fun savePauseEnabled(value: Boolean) {
        pauseEnabled = value
        prefs.edit().putBoolean("intentional_pause", value).apply()
    }

    fun isPaused(app: AppItem): Boolean = when (app.packageName) {
        in pauseOn -> true
        in pauseOff -> false
        else -> app.distracting
    }

    fun setPaused(packageName: String, paused: Boolean) {
        pauseOn = if (paused) pauseOn + packageName else pauseOn - packageName
        pauseOff = if (paused) pauseOff - packageName else pauseOff + packageName
        prefs.edit().putStringSet("pause_on", pauseOn).putStringSet("pause_off", pauseOff).apply()
    }

    fun saveClockFormat(value: ClockFormat) {
        clockFormat = value
        prefs.edit().putString("clock_format", value.name).apply()
    }

    fun saveTheme(value: ZenTheme) {
        theme = value
        prefs.edit()
            .putString("palette", value.palette.name)
            .putString("pattern", value.pattern.name)
            .apply()
    }

    fun nameOf(app: AppItem): String = customNames[app.packageName] ?: app.label

    /** A blank name goes back to the app's own label. */
    fun rename(packageName: String, name: String) {
        val trimmed = name.trim()
        customNames =
            if (trimmed.isEmpty()) customNames - packageName else customNames + (packageName to trimmed)
        prefs.edit().putString("custom_names", JSONObject(customNames).toString()).apply()
    }

    fun recordOpen() = updateStats { it.copy(opens = it.opens + 1) }
    fun recordPause() = updateStats { it.copy(pauses = it.pauses + 1) }
    fun recordBlocked() = updateStats { it.copy(blocked = it.blocked + 1) }

    /** Reads today's counts, which start again from zero when the date changes. */
    fun refreshStats() {
        stats = if (prefs.getString("stats_day", null) == today()) {
            TodayStats(
                opens = prefs.getInt("stats_opens", 0),
                pauses = prefs.getInt("stats_intentional_pauses", 0),
                blocked = prefs.getInt("stats_blocked_notifications", 0)
            )
        } else {
            TodayStats()
        }
    }

    private fun updateStats(change: (TodayStats) -> TodayStats) {
        refreshStats()
        stats = change(stats)
        prefs.edit()
            .putString("stats_day", today())
            .putInt("stats_opens", stats.opens)
            .putInt("stats_intentional_pauses", stats.pauses)
            .putInt("stats_blocked_notifications", stats.blocked)
            .apply()
    }

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun readSet(key: String): Set<String> = prefs.getStringSet(key, null)?.toSet().orEmpty()

    private fun readHomeApps(): List<String> {
        val saved = prefs.getStringSet("allowed_packages", null) ?: return defaultHomeApps(context)
        val order = prefs.getString("allowed_package_order", null).orEmpty().split("|")
        return order.distinct().filter { it in saved } + (saved - order.toSet()).sorted()
    }

    private fun readClockFormat(): ClockFormat {
        prefs.getString("clock_format", null)?.let { name ->
            return ClockFormat.entries.find { it.name == name } ?: ClockFormat.SYSTEM
        }
        if (!prefs.contains("is_24_hour")) return ClockFormat.SYSTEM
        return if (prefs.getBoolean("is_24_hour", true)) ClockFormat.H24 else ClockFormat.H12
    }

    private fun readTheme(): ZenTheme {
        val palette = prefs.getString("palette", null)
            ?: return ZenTheme.fromLegacyName(prefs.getString("bg_theme", null))
        val pattern = prefs.getString("pattern", null)
        return ZenTheme(
            Palette.entries.find { it.name == palette } ?: Palette.BLACK,
            Pattern.entries.find { it.name == pattern } ?: Pattern.PLAIN
        )
    }

    private fun readNames(): Map<String, String> = runCatching {
        val json = JSONObject(prefs.getString("custom_names", null) ?: "{}")
        json.keys().asSequence().associateWith { json.getString(it) }
    }.getOrDefault(emptyMap())
}
