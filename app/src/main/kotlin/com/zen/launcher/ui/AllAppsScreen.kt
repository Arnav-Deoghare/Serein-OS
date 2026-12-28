package com.zen.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zen.launcher.data.AppItem
import com.zen.launcher.data.ZenStore
import com.zen.launcher.data.searchApps

@Composable
fun AllAppsScreen(
    store: ZenStore,
    apps: List<AppItem>?,
    pause: OpeningPause,
    onOpen: (AppItem) -> Unit,
    onOptions: (AppItem) -> Unit,
    onSettings: () -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    val results = remember(apps, query, store.customNames) {
        searchApps(apps.orEmpty(), query, store::nameOf)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query) { list.scrollToItem(0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp).padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ZenLink("‹  home", muted = true, onClick = onBack)
            ZenLink("settings", muted = true, onClick = onSettings)
        }
        SearchField(
            value = query,
            onValueChange = {
                pause.cancel()
                query = it
            },
            modifier = Modifier.padding(horizontal = 8.dp).focusRequester(focus),
            onGo = { if (query.isNotBlank()) results.firstOrNull()?.let(onOpen) }
        )
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(results, key = { it.packageName }) { app ->
                LaunchRow(
                    app = app,
                    name = store.nameOf(app),
                    countdown = pause.countdownFor(app),
                    showIcon = store.showIcons,
                    fontSize = 19.sp,
                    onOpen = { onOpen(app) },
                    onOptions = { onOptions(app) }
                )
            }
            if (apps != null && results.isEmpty()) {
                item { BodyText("No apps match “${query.trim()}”.") }
            }
        }
    }
}
