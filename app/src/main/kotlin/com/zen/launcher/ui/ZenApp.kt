package com.zen.launcher.ui

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zen.launcher.data.AppItem
import com.zen.launcher.data.isNotificationAccessOn
import com.zen.launcher.updates.UpdateChecker
import com.zen.launcher.zen

enum class Screen { HOME, ALL_APPS, SETTINGS, HOME_APPS, PAUSE, NOTIFICATIONS }

/** [homePresses] goes up each time the Home button is pressed while Zen is already open. */
@Composable
fun ZenApp(homePresses: Int) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val store = context.zen.store
    val repository = context.zen.apps
    val apps = repository.apps

    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var optionsFor by remember { mutableStateOf<AppItem?>(null) }
    val pause = remember { OpeningPause() }

    var resumes by remember { mutableIntStateOf(0) }
    var accessOn by remember { mutableStateOf(isNotificationAccessOn(context)) }
    var isDefaultHome by remember { mutableStateOf(context.isDefaultHome()) }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefaultHome = context.isDefaultHome()
    }

    fun go(to: Screen) {
        pause.cancel()
        screen = to
    }

    fun launch(app: AppItem) {
        val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent == null) {
            Toast.makeText(context, "${store.nameOf(app)} is no longer available", Toast.LENGTH_SHORT).show()
            repository.refresh()
        } else if (context.open(intent)) {
            store.recordOpen()
            screen = Screen.HOME
        }
    }

    fun open(app: AppItem) {
        if (!store.pauseEnabled || !store.isPaused(app)) {
            pause.cancel()
            launch(app)
        } else if (pause.start(app)) {
            store.recordPause()
        }
    }

    fun setDefaultHome() {
        val request = context.homeRoleRequest()
        if (request == null || runCatching { roleRequest.launch(request) }.isFailure) context.openHomeSettings()
    }

    OnResumeAndStop(
        onResume = {
            resumes++
            accessOn = isNotificationAccessOn(context)
            isDefaultHome = context.isDefaultHome()
            store.refreshStats()
            context.zen.blockedLog.removeOld()
            UpdateChecker.checkOnLaunch(context)
        },
        // Without this, an app could open by itself after the user has already left Zen.
        onStop = { pause.cancel() }
    )

    LaunchedEffect(homePresses) {
        if (homePresses > 0) {
            optionsFor = null
            go(Screen.HOME)
        }
    }

    LaunchedEffect(pause.app) {
        val app = pause.app ?: return@LaunchedEffect
        pause.countDown()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        pause.cancel()
        launch(app)
    }

    @Composable
    fun Screens() {
        // As the home app there is nowhere to go back to, so Back stays on this screen.
        BackHandler(enabled = isDefaultHome || screen != Screen.HOME || pause.app != null) {
            when {
                pause.app != null -> pause.cancel()
                screen in SettingsPages -> go(Screen.SETTINGS)
                else -> go(Screen.HOME)
            }
        }

        Crossfade(screen, animationSpec = tween(160), label = "screen") { current ->
            when (current) {
                Screen.HOME -> HomeScreen(
                    store = store,
                    apps = apps,
                    pause = pause,
                    resumes = resumes,
                    onOpen = ::open,
                    onOptions = {
                        pause.cancel()
                        optionsFor = it
                    },
                    onAllApps = { go(Screen.ALL_APPS) },
                    onSettings = { go(Screen.SETTINGS) }
                )
                Screen.ALL_APPS -> AllAppsScreen(
                    store = store,
                    apps = apps,
                    pause = pause,
                    onOpen = ::open,
                    onOptions = {
                        pause.cancel()
                        optionsFor = it
                    },
                    onSettings = { go(Screen.SETTINGS) },
                    onBack = { go(Screen.HOME) }
                )
                Screen.SETTINGS -> SettingsScreen(
                    store = store,
                    homeAppCount = apps.orEmpty().count { it.packageName in store.homeApps },
                    isDefaultHome = isDefaultHome,
                    onSetDefaultHome = ::setDefaultHome,
                    onNavigate = ::go,
                    onBack = { go(Screen.HOME) }
                )
                Screen.HOME_APPS -> HomeAppsScreen(store, apps) { go(Screen.SETTINGS) }
                Screen.PAUSE -> PauseScreen(store, apps) { go(Screen.SETTINGS) }
                Screen.NOTIFICATIONS -> NotificationsScreen(
                    store, context.zen.blockedLog, apps, accessOn
                ) { go(Screen.SETTINGS) }
            }
        }
        optionsFor?.let { AppOptionsDialog(it, store) { optionsFor = null } }
    }

    ZenMaterialTheme(store.theme.palette) {
        MatchSystemBars()
        Box(Modifier.fillMaxSize().zenBackground(store.theme)) {
            if (!store.onboardingDone) {
                OnboardingScreen(store, apps, accessOn, isDefaultHome, ::setDefaultHome)
            } else {
                Screens()
            }
        }
    }
}

private val SettingsPages = setOf(Screen.HOME_APPS, Screen.PAUSE, Screen.NOTIFICATIONS)

@Composable
private fun OnResumeAndStop(onResume: () -> Unit, onStop: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> onResume()
                Lifecycle.Event.ON_STOP -> onStop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun MatchSystemBars() {
    val colors = LocalZenColors.current
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val bg = colors.bg.toArgb()
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.setBackgroundDrawable(ColorDrawable(bg))
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = colors.isLight
            isAppearanceLightNavigationBars = colors.isLight
        }
    }
}
