package com.zen.launcher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zen.launcher.data.AppItem
import com.zen.launcher.data.ClockFormat
import com.zen.launcher.data.ZenStore
import com.zen.launcher.updates.UpdateChecker
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    store: ZenStore,
    apps: List<AppItem>?,
    pause: OpeningPause,
    resumes: Int,
    onOpen: (AppItem) -> Unit,
    onOptions: (AppItem) -> Unit,
    onAllApps: () -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    val homeApps = remember(apps, store.homeApps) {
        val byPackage = apps.orEmpty().associateBy { it.packageName }
        store.homeApps.mapNotNull { byPackage[it] }
    }
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    val openAllApps by rememberUpdatedState(onAllApps)
    val openSettings by rememberUpdatedState(onSettings)
    val swipes = remember(threshold) {
        SwipeAtEdge(threshold, onUp = { openAllApps() }, onDown = { context.openNotificationShade() })
    }

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { pause.cancel() }, onLongPress = { openSettings() })
            }
            .nestedScroll(swipes)
            // Never scrolls. It lets a swipe start outside the list, such as on the bottom row.
            .scrollable(rememberScrollableState { 0f }, Orientation.Vertical)
            .padding(horizontal = 32.dp)
    ) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item {
                Spacer(Modifier.height(72.dp))
                Clock(store.clockFormat, resumes)
                Spacer(Modifier.height(40.dp))
            }
            items(homeApps, key = { it.packageName }) { app ->
                LaunchRow(
                    app = app,
                    name = store.nameOf(app),
                    countdown = pause.countdownFor(app),
                    showIcon = store.showIcons,
                    fontSize = 24.sp,
                    onOpen = { onOpen(app) },
                    onOptions = { onOptions(app) }
                )
            }
            if (apps != null && homeApps.isEmpty()) {
                item { BodyText("Swipe up to find an app. Long-press it to add it here.") }
            }
        }
        val update by UpdateChecker.homePrompt.collectAsState()
        update?.let { UpdateCard(it) }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ZenLink("phone", muted = true) {
                pause.cancel()
                context.openPhone()
            }
            ZenLink("all apps", muted = true, onClick = onAllApps)
        }
    }
}

@Composable
private fun Clock(format: ClockFormat, resumes: Int) {
    val context = LocalContext.current
    val colors = LocalZenColors.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Restarting on resume matters because the delay does not advance while the phone sleeps.
    LaunchedEffect(resumes) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000 - now % 60_000)
        }
    }
    val is24Hour = when (format) {
        ClockFormat.SYSTEM -> DateFormat.is24HourFormat(context)
        ClockFormat.H12 -> false
        ClockFormat.H24 -> true
    }
    val date = Date(now)
    fun text(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault()).format(date)

    Column {
        Row(
            Modifier
                .clickable(role = Role.Button, onClickLabel = "Open alarms") { context.openAlarms() }
                .padding(horizontal = 8.dp)
        ) {
            Text(
                text(if (is24Hour) "HH:mm" else "h:mm"),
                color = colors.text,
                fontSize = 72.sp,
                fontWeight = FontWeight.Thin,
                maxLines = 1,
                modifier = Modifier.alignByBaseline()
            )
            if (!is24Hour) {
                Text(
                    text("a"),
                    color = colors.muted,
                    fontSize = 20.sp,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp).alignByBaseline()
                )
            }
        }
        ZenLink(text("EEE, d MMM"), muted = true, fontSize = 16.sp) { context.openCalendar() }
    }
}

/** Reports a drag that starts when the list has nowhere left to scroll in that direction. */
private class SwipeAtEdge(
    private val threshold: Float,
    private val onUp: () -> Unit,
    private val onDown: () -> Unit
) : NestedScrollConnection {
    private var distance = 0f
    private var listMoved = false

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.Drag) return Offset.Zero
        if (consumed.y != 0f) listMoved = true
        distance += available.y
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val swiped = if (listMoved) 0f else distance
        distance = 0f
        listMoved = false
        when {
            swiped < -threshold -> onUp()
            swiped > threshold -> onDown()
            else -> return Velocity.Zero
        }
        return available
    }
}
