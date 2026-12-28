package com.zen.launcher

import android.app.Application
import android.content.Context
import com.zen.launcher.data.AppRepository
import com.zen.launcher.data.BlockedLog
import com.zen.launcher.data.ZenStore

/** Owns the state shared by the launcher screen and the notification service. */
class ZenApplication : Application() {
    val store by lazy { ZenStore(this) }
    val blockedLog by lazy { BlockedLog(this) }
    val apps by lazy { AppRepository(this) }
}

val Context.zen: ZenApplication get() = applicationContext as ZenApplication
