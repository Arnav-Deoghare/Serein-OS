package com.zen.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import org.robolectric.Shadows.shadowOf

fun Context.installFakeApp(
    packageName: String,
    label: String,
    category: Int = ApplicationInfo.CATEGORY_UNDEFINED
) {
    val appInfo = ApplicationInfo().apply {
        this.packageName = packageName
        this.category = category
        name = label
        nonLocalizedLabel = label
        flags = ApplicationInfo.FLAG_INSTALLED
    }
    val activity = ActivityInfo().apply {
        this.packageName = packageName
        name = "$packageName.Main"
        nonLocalizedLabel = label
        applicationInfo = appInfo
        exported = true
    }
    val shadow = shadowOf(packageManager)
    shadow.installPackage(
        PackageInfo().apply {
            this.packageName = packageName
            applicationInfo = appInfo
        }
    )
    shadow.addOrUpdateActivity(activity)
    shadow.addIntentFilterForActivity(
        ComponentName(packageName, activity.name),
        IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
    )
}
