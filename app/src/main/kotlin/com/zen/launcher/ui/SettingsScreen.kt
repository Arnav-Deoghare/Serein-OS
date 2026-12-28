package com.zen.launcher.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zen.launcher.data.ClockFormat
import com.zen.launcher.data.Palette
import com.zen.launcher.data.Pattern
import com.zen.launcher.data.ZenStore
import com.zen.launcher.updates.UpdateChecker

@Composable
fun SettingsScreen(
    store: ZenStore,
    homeAppCount: Int,
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onNavigate: (Screen) -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 32.dp)
    ) {
        ScreenTitle("Settings", onBack)

        if (!isDefaultHome) {
            Spacer(Modifier.height(8.dp))
            BodyText("Zen is not your home app yet, so the Home button opens a different launcher.")
            ZenLink("Set Zen as home app", onClick = onSetDefaultHome)
        }

        SectionTitle("Apps")
        NavRow("Home screen apps", "$homeAppCount") { onNavigate(Screen.HOME_APPS) }
        NavRow("Opening pause", if (store.pauseEnabled) "on" else "off") { onNavigate(Screen.PAUSE) }
        NavRow(
            "Notifications",
            if (store.blockedApps.isEmpty()) "none blocked" else "${store.blockedApps.size} blocked"
        ) { onNavigate(Screen.NOTIFICATIONS) }

        SectionTitle("Clock")
        ChoiceRow(ClockFormat.entries, store.clockFormat, { it.label }, store::saveClockFormat)

        SectionTitle("Colour")
        ChoiceRow(Palette.entries, store.theme.palette, { it.label }) {
            store.saveTheme(store.theme.copy(palette = it))
        }
        SectionTitle("Pattern")
        ChoiceRow(Pattern.entries, store.theme.pattern, { it.label }) {
            store.saveTheme(store.theme.copy(pattern = it))
        }
        Spacer(Modifier.height(12.dp))
        SwitchRow("Show app icons", store.showIcons, store::saveShowIcons)

        SectionTitle("Today")
        StatRow("Apps opened from Zen", store.stats.opens)
        StatRow("Opening pauses", store.stats.pauses)
        StatRow("Notifications blocked", store.stats.blocked)

        SectionTitle("App updates")
        val update by UpdateChecker.state.collectAsState()
        UpdateRows(update)
    }
}

@Composable
private fun StatRow(label: String, value: Int) {
    val colors = LocalZenColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(label, color = colors.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("$value", color = colors.muted, fontSize = 16.sp)
    }
}
