package com.zen.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zen.launcher.data.AppItem
import com.zen.launcher.data.ZenStore
import com.zen.launcher.data.protectedApps
import com.zen.launcher.data.searchApps

private const val LAST_STEP = 2

@Composable
fun OnboardingScreen(
    store: ZenStore,
    apps: List<AppItem>?,
    accessOn: Boolean,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = step > 0) { step-- }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 40.dp, bottom = 8.dp)) {
        Column(Modifier.weight(1f)) {
            when (step) {
                0 -> ChooseHomeApps(store, apps)
                1 -> ChooseBlockedApps(store, apps, accessOn)
                else -> BecomeHomeApp(isDefaultHome, onSetDefaultHome)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ZenLink(if (step > 0) "back" else "", muted = true) { if (step > 0) step-- }
            ZenLink(if (step == LAST_STEP) "finish" else "next") {
                if (step == LAST_STEP) store.finishOnboarding() else step++
            }
        }
    }
}

@Composable
private fun ChooseHomeApps(store: ZenStore, apps: List<AppItem>?) {
    var query by remember { mutableStateOf("") }
    // Selected apps start at the top, but rows stay put while the user is choosing.
    val startingApps = remember { store.homeApps.toSet() }
    val results = remember(apps, query) {
        searchApps(apps.orEmpty(), query, store::nameOf).sortedByDescending { it.packageName in startingApps }
    }
    ScreenTitle("Welcome to Zen")
    BodyText("Choose what belongs on your home screen. Every other app stays one swipe away.")
    SearchField(query, { query = it }, Modifier.padding(8.dp))
    LazyColumn {
        items(results, key = { it.packageName }) { app ->
            SwitchRow(
                label = app.label,
                checked = app.packageName in store.homeApps,
                onChange = { store.setOnHome(app.packageName, it) }
            )
        }
    }
}

@Composable
private fun ChooseBlockedApps(store: ZenStore, apps: List<AppItem>?, accessOn: Boolean) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val essential = remember { protectedApps(context) }
    val results = remember(apps, query) { searchApps(apps.orEmpty(), query, store::nameOf) }
    ScreenTitle("Quiet the noise")
    LazyColumn {
        item { NotificationAccess(accessOn) }
        item { BodyText("You can skip this and choose later in Settings.") }
        item { SearchField(query, { query = it }, Modifier.padding(8.dp)) }
        items(results, key = { it.packageName }) { app -> BlockSwitch(store, app, essential) }
    }
}

@Composable
private fun BecomeHomeApp(isDefaultHome: Boolean, onSetDefaultHome: () -> Unit) {
    val context = LocalContext.current
    ScreenTitle("Make it home")
    if (isDefaultHome) {
        BodyText("Zen is your home app.")
    } else {
        BodyText("Set Zen as your home app so the Home button brings you here.")
        ZenLink("Set Zen as home app", onClick = onSetDefaultHome)
        ZenLink("Choose in system settings", muted = true) { context.openHomeSettings() }
    }
    SectionTitle("Getting around")
    BodyText("Swipe up to search all your apps.")
    BodyText("Swipe down to see your notifications.")
    BodyText("Long-press an app to rename it, remove it or change its pause.")
    BodyText("Long-press an empty area to open Settings.")
    BodyText("Tap the clock for alarms, or the date for your calendar.")
}
