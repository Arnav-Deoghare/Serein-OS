package com.zen.launcher.data

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zen.launcher.services.NotificationFilterService
import org.json.JSONArray
import org.json.JSONObject

private val EssentialCategories = setOf(
    Notification.CATEGORY_CALL,
    "missed_call", // Notification.CATEGORY_MISSED_CALL, added in API 31
    Notification.CATEGORY_ALARM,
    Notification.CATEGORY_SYSTEM
)

/**
 * Only apps the user picked are ever blocked, and even then calls, alarms, system alerts and
 * notifications the system will not let us dismiss are left alone.
 */
fun shouldBlock(
    packageName: String,
    category: String?,
    isClearable: Boolean,
    blockedApps: Set<String>,
    protectedApps: Set<String>
): Boolean = packageName in blockedApps &&
    packageName !in protectedApps &&
    category !in EssentialCategories &&
    isClearable

/** Phone, text message, clock and system apps, which can never be blocked. */
fun protectedApps(context: Context): Set<String> = setOfNotNull(
    context.packageName,
    "android",
    "com.android.systemui",
    "com.android.phone",
    "com.android.server.telecom",
    "com.android.cellbroadcastreceiver",
    "com.google.android.cellbroadcastreceiver",
    defaultDialer(context),
    defaultSmsApp(context),
    resolvePackage(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
)

fun isNotificationAccessOn(context: Context): Boolean {
    val service = ComponentName(context, NotificationFilterService::class.java)
    return Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        .orEmpty()
        .split(":")
        .any { ComponentName.unflattenFromString(it) == service }
}

data class BlockedNotification(
    val key: String,
    val packageName: String,
    val title: String,
    val text: String,
    val time: Long
)

/** Blocked notifications from the last week, kept on this device so nothing is lost. */
class BlockedLog(context: Context) {
    private val prefs = context.getSharedPreferences("blocked_notifications", Context.MODE_PRIVATE)

    var entries by mutableStateOf(read())
        private set

    fun add(entry: BlockedNotification) {
        // Apps often post the same notification again, so an identical one only moves up.
        val others = entries.filterNot {
            it.key == entry.key && it.title == entry.title && it.text == entry.text
        }
        save(trim(listOf(entry) + others, entry.time))
    }

    fun clear() = save(emptyList())

    fun removeOld(now: Long = System.currentTimeMillis()) {
        val kept = trim(entries, now)
        if (kept.size != entries.size) save(kept)
    }

    private fun trim(list: List<BlockedNotification>, now: Long) =
        list.filter { now - it.time < KEEP_MILLIS }.take(MAX_ENTRIES)

    private fun save(list: List<BlockedNotification>) {
        entries = list
        val json = JSONArray()
        list.forEach {
            json.put(
                JSONObject()
                    .put("key", it.key)
                    .put("package", it.packageName)
                    .put("title", it.title)
                    .put("text", it.text)
                    .put("time", it.time)
            )
        }
        prefs.edit().putString("entries", json.toString()).apply()
    }

    private fun read(): List<BlockedNotification> = runCatching {
        val json = JSONArray(prefs.getString("entries", null) ?: "[]")
        List(json.length()) { json.getJSONObject(it) }.map {
            BlockedNotification(
                key = it.getString("key"),
                packageName = it.getString("package"),
                title = it.getString("title"),
                text = it.getString("text"),
                time = it.getLong("time")
            )
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val MAX_ENTRIES = 200
        const val KEEP_MILLIS = 7L * 24 * 60 * 60 * 1000
    }
}
