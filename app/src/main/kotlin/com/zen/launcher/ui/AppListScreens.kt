package com.zen.launcher.ui

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.zen.launcher.data.AppItem
import com.zen.launcher.data.BlockedLog
import com.zen.launcher.data.BlockedNotification
import com.zen.launcher.data.ZenStore
import com.zen.launcher.data.protectedApps
import com.zen.launcher.data.searchApps

@Composable
private fun ListScreen(
    title: String,
    onBack: () -> Unit,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
    ) {
        item(key = "title") { ScreenTitle(title, onBack) }
        content()
    }
}

@Composable
private fun rowIcon(store: ZenStore, app: AppItem): (@Composable () -> Unit)? =
    if (store.showIcons) ({ AppIcon(app.packageName, 24.dp) }) else null

@Composable
fun HomeAppsScreen(store: ZenStore, apps: List<AppItem>?, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val reorder = remember { ReorderState(listState) }
    val byPackage = remember(apps) { apps.orEmpty().associateBy { it.packageName } }
    // Reordered live while dragging, then saved when the row is dropped.
    var order by remember(store.homeApps) { mutableStateOf(store.homeApps) }
    val onHome = order.mapNotNull { byPackage[it] }
    val others = remember(apps, order, query, store.customNames) {
        searchApps(apps.orEmpty().filter { it.packageName !in order }, query, store::nameOf)
    }
    SideEffect {
        reorder.canMoveTo = { it in order }
        reorder.onMove = { from, to -> order = order.moved(from as String, to as String) }
        reorder.onDone = { store.saveHomeApps(order) }
    }

    ListScreen("Home screen apps", onBack, listState) {
        if (onHome.isNotEmpty()) {
            item(key = "hint") { BodyText("Drag the handle to change the order.") }
        }
        items(onHome, key = { it.packageName }) { app ->
            val key = app.packageName
            val dragged = reorder.draggedKey == key
            // Neighbours on screen, since removed apps can still have a place in the saved order.
            val index = onHome.indexOf(app)
            fun move(to: AppItem) = store.saveHomeApps(order.moved(key, to.packageName))
            Row(
                Modifier
                    .zIndex(if (dragged) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (dragged) reorder.offset else 0f
                        alpha = if (dragged) 0.7f else 1f
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(TouchTarget)
                        .dragHandle(reorder, key)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center
                ) {
                    Text("≡", color = LocalZenColors.current.muted, fontSize = 24.sp)
                }
                SwitchRow(
                    label = store.nameOf(app),
                    checked = true,
                    onChange = { store.setOnHome(key, false) },
                    icon = rowIcon(store, app),
                    modifier = Modifier.semantics {
                        customActions = listOfNotNull(
                            onHome.getOrNull(index - 1)?.let {
                                CustomAccessibilityAction("Move up") { move(it); true }
                            },
                            onHome.getOrNull(index + 1)?.let {
                                CustomAccessibilityAction("Move down") { move(it); true }
                            }
                        )
                    }
                )
            }
        }
        item(key = "others") { SectionTitle("Add more") }
        item(key = "search") { SearchField(query, { query = it }, Modifier.padding(horizontal = 8.dp)) }
        items(others, key = { it.packageName }) { app ->
            SwitchRow(
                label = store.nameOf(app),
                checked = false,
                onChange = { store.setOnHome(app.packageName, true) },
                icon = rowIcon(store, app)
            )
        }
    }
}

@Composable
fun PauseScreen(store: ZenStore, apps: List<AppItem>?, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(apps, query, store.customNames) {
        searchApps(apps.orEmpty(), query, store::nameOf)
    }
    ListScreen("Opening pause", onBack) {
        item(key = "about") {
            BodyText(
                "Waits $PAUSE_SECONDS seconds before an app opens, so you can change your mind. " +
                    "Tap anywhere else to cancel. It starts on for social, video, news and game apps."
            )
        }
        item(key = "master") {
            SwitchRow("Use opening pause", store.pauseEnabled, store::savePauseEnabled)
        }
        if (store.pauseEnabled) {
            item(key = "search") { SearchField(query, { query = it }, Modifier.padding(8.dp)) }
            items(results, key = { it.packageName }) { app ->
                SwitchRow(
                    label = store.nameOf(app),
                    checked = store.isPaused(app),
                    onChange = { store.setPaused(app.packageName, it) },
                    icon = rowIcon(store, app)
                )
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    store: ZenStore,
    log: BlockedLog,
    apps: List<AppItem>?,
    accessOn: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    val names = remember(apps, store.customNames) {
        apps.orEmpty().associate { it.packageName to store.nameOf(it) }
    }
    val essential = remember { protectedApps(context) }
    val results = remember(apps, query, store.customNames) {
        searchApps(apps.orEmpty(), query, store::nameOf)
    }

    ListScreen("Notifications", onBack) {
        item(key = "access") { NotificationAccess(accessOn) }

        if (log.entries.isNotEmpty()) {
            item(key = "blocked-title") { SectionTitle("Blocked in the last 7 days") }
            // The same notification key can appear twice with different text, so rows have no key.
            items(if (showAll) log.entries else log.entries.take(5)) { entry ->
                BlockedRow(entry, names[entry.packageName] ?: entry.packageName) {
                    context.packageManager.getLaunchIntentForPackage(entry.packageName)
                        ?.let { context.open(it) }
                }
            }
            item(key = "blocked-actions") {
                Row {
                    if (log.entries.size > 5) {
                        ZenLink(if (showAll) "show fewer" else "show all ${log.entries.size}") {
                            showAll = !showAll
                        }
                    }
                    ZenLink("clear list", muted = true) { log.clear() }
                }
            }
        }

        item(key = "apps-title") { SectionTitle("Block notifications from") }
        item(key = "search") { SearchField(query, { query = it }, Modifier.padding(horizontal = 8.dp)) }
        items(results, key = { it.packageName }) { app ->
            BlockSwitch(store, app, essential)
        }
    }
}

/** Phone, message and clock apps are shown but cannot be blocked. */
@Composable
fun BlockSwitch(store: ZenStore, app: AppItem, essential: Set<String>) {
    val isEssential = app.packageName in essential
    SwitchRow(
        label = store.nameOf(app),
        detail = if (isEssential) "Always allowed" else null,
        checked = !isEssential && app.packageName in store.blockedApps,
        enabled = !isEssential,
        onChange = { store.setBlocked(app.packageName, it) },
        icon = rowIcon(store, app)
    )
}

@Composable
fun NotificationAccess(accessOn: Boolean) {
    val context = LocalContext.current
    Column {
        BodyText(
            if (accessOn) {
                "Zen dismisses notifications from the apps you turn on below and keeps them here for " +
                    "a week. Calls and alarms always come through. A blocked notification may still " +
                    "make a sound before Zen removes it."
            } else {
                "Blocking is off until you give Zen notification access. Nothing is blocked unless " +
                    "you choose the app. Calls, alarms and text messages always come through."
            }
        )
        ZenLink(if (accessOn) "Notification access is on" else "Give notification access") {
            context.openNotificationAccess()
        }
    }
}

@Composable
private fun BlockedRow(entry: BlockedNotification, appName: String, onClick: () -> Unit) {
    val colors = LocalZenColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open $appName", onClick = onClick)
            .heightIn(min = TouchTarget)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Text("$appName · ${DateUtils.getRelativeTimeSpanString(entry.time)}", color = colors.muted, fontSize = 13.sp)
        if (entry.title.isNotBlank()) {
            Text(entry.title, color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        if (entry.text.isNotBlank()) {
            Text(entry.text, color = colors.text, fontSize = 14.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = colors.divider)
}
