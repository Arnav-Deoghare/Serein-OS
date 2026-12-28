package com.zen.launcher.launcher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.zen.launcher.ui.ZenApp

class LauncherActivity : ComponentActivity() {
    private var homePresses by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZenApp(homePresses) }
    }

    /** Pressing Home while Zen is open arrives here, because the activity is singleTask. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        homePresses++
    }
}
