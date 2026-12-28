package com.zen.launcher.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zen.launcher.data.AppItem
import kotlinx.coroutines.delay

const val PAUSE_SECONDS = 3

/** The short wait before a distracting app opens. Only one app can be waiting at a time. */
@Stable
class OpeningPause {
    var app by mutableStateOf<AppItem?>(null)
        private set
    private var secondsLeft by mutableIntStateOf(0)

    fun countdownFor(other: AppItem): Int? =
        secondsLeft.takeIf { app?.packageName == other.packageName }

    /** Returns false if this app is already counting down, so an extra tap does not restart it. */
    fun start(newApp: AppItem): Boolean {
        if (app?.packageName == newApp.packageName) return false
        secondsLeft = PAUSE_SECONDS
        app = newApp
        return true
    }

    fun cancel() {
        app = null
    }

    suspend fun countDown() {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
    }
}
