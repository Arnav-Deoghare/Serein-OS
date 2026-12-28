package com.zen.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** [distracting] apps get the opening pause unless the user says otherwise. */
data class AppItem(val label: String, val packageName: String, val distracting: Boolean = false)

/** The installed apps, kept up to date while apps are installed, updated and removed. */
class AppRepository(private val context: Context) {
    private val scope: CoroutineScope = MainScope()
    private var loading: Job? = null

    /** Null until the first load finishes. */
    var apps by mutableStateOf<List<AppItem>?>(null)
        private set

    init {
        context.getSystemService(LauncherApps::class.java)?.registerCallback(
            object : LauncherApps.Callback() {
                override fun onPackageAdded(packageName: String?, user: UserHandle?) = refresh()
                override fun onPackageRemoved(packageName: String?, user: UserHandle?) = refresh()
                override fun onPackageChanged(packageName: String?, user: UserHandle?) = refresh()
                override fun onPackagesAvailable(
                    packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean
                ) = refresh()
                override fun onPackagesUnavailable(
                    packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean
                ) = refresh()
            },
            Handler(Looper.getMainLooper())
        )
        refresh()
    }

    fun refresh() {
        loading?.cancel()
        loading = scope.launch {
            apps = withContext(Dispatchers.IO) { queryLauncherApps(context) }
        }
    }
}

fun queryLauncherApps(context: Context): List<AppItem> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
        .map {
            AppItem(
                label = it.loadLabel(pm).toString(),
                packageName = it.activityInfo.packageName,
                distracting = isDistracting(it.activityInfo.applicationInfo?.category)
            )
        }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

fun isDistracting(category: Int?): Boolean = when (category) {
    ApplicationInfo.CATEGORY_SOCIAL,
    ApplicationInfo.CATEGORY_VIDEO,
    ApplicationInfo.CATEGORY_GAME,
    ApplicationInfo.CATEGORY_NEWS -> true
    else -> false
}

fun defaultDialer(context: Context): String? =
    context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage

fun defaultSmsApp(context: Context): String? =
    runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()

fun resolvePackage(context: Context, intent: Intent): String? =
    intent.resolveActivity(context.packageManager)?.packageName?.takeIf { it != "android" }

/**
 * What a new user starts with. Phone is left out because the home screen always has a phone link,
 * and apps that are not installed are not shown.
 */
fun defaultHomeApps(context: Context): List<String> = listOfNotNull(
    defaultSmsApp(context),
    resolvePackage(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
    "com.whatsapp",
    "com.google.android.apps.maps",
    "com.spotify.music",
    "com.amazon.kindle"
).distinct()

/** Apps whose name, custom or original, matches. Names that start with the query come first. */
fun searchApps(apps: List<AppItem>, query: String, nameOf: (AppItem) -> String): List<AppItem> {
    val q = query.trim()
    val sorted = apps.sortedBy { nameOf(it).lowercase(Locale.getDefault()) }
    if (q.isEmpty()) return sorted
    return sorted
        .filter { nameOf(it).contains(q, ignoreCase = true) || it.label.contains(q, ignoreCase = true) }
        .sortedByDescending { nameOf(it).startsWith(q, ignoreCase = true) }
}
