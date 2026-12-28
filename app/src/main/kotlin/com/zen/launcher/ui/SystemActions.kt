package com.zen.launcher.ui

import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.widget.Toast

/** Starts the first of [intents] that works. Tells the user if none do. */
fun Context.open(vararg intents: Intent): Boolean {
    val opened = intents.any { intent ->
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
    if (!opened) Toast.makeText(this, "Nothing on this phone can open that", Toast.LENGTH_SHORT).show()
    return opened
}

fun Context.openPhone() = open(Intent(Intent.ACTION_DIAL))

fun Context.openAlarms() = open(Intent(AlarmClock.ACTION_SHOW_ALARMS))

fun Context.openCalendar() = open(
    Intent(
        Intent.ACTION_VIEW,
        CalendarContract.CONTENT_URI.buildUpon()
            .appendPath("time")
            .appendPath(System.currentTimeMillis().toString())
            .build()
    ),
    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
)

fun Context.openAppInfo(packageName: String) =
    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

fun Context.openNotificationAccess() = open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

fun Context.openHomeSettings() = open(Intent(Settings.ACTION_HOME_SETTINGS), Intent(Settings.ACTION_SETTINGS))

/** The system prompt to become the home app, or null where only the settings page can do it. */
fun Context.homeRoleRequest(): Intent? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val roles = getSystemService(RoleManager::class.java) ?: return null
    if (!roles.isRoleAvailable(RoleManager.ROLE_HOME) || roles.isRoleHeld(RoleManager.ROLE_HOME)) return null
    return roles.createRequestRoleIntent(RoleManager.ROLE_HOME)
}

fun Context.isDefaultHome(): Boolean {
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return packageManager.resolveActivity(home, 0)?.activityInfo?.packageName == packageName
}

/** Android has no public call for this. Launchers use this one, and nothing happens if it is missing. */
@SuppressLint("WrongConstant", "PrivateApi")
fun Context.openNotificationShade() {
    runCatching {
        Class.forName("android.app.StatusBarManager")
            .getMethod("expandNotificationsPanel")
            .invoke(getSystemService("statusbar"))
    }
}
