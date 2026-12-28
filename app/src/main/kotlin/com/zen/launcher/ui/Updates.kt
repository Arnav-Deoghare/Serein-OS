package com.zen.launcher.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zen.launcher.updates.UpdateChecker
import com.zen.launcher.updates.UpdateState

private const val INSTALL_PERMISSION_TEXT =
    "Allow Zen to install apps on the settings page that opened, then come back and tap Update."

/** The update card on the home screen. "Not now" hides it until there is a newer version. */
@Composable
fun UpdateCard(state: UpdateState) {
    val context = LocalContext.current
    val update = { UpdateChecker.startUpdate(context) }
    when (state) {
        is UpdateState.Available ->
            Card("Update available", state.notes.ifBlank { "Version ${state.version}" }, "Update", update)
        is UpdateState.NeedsInstallPermission ->
            Card("One more step", INSTALL_PERMISSION_TEXT, "Update", update)
        is UpdateState.Downloading ->
            Card("Downloading update", "${state.percent}%", percent = state.percent)
        is UpdateState.ReadyToInstall ->
            Card("Ready to install", "Android will ask you to confirm.", "Install", update)
        is UpdateState.Failed -> Card("The update didn't work", state.message, "Try again", update)
        else -> Unit
    }
}

@Composable
private fun Card(
    title: String,
    body: String,
    action: String? = null,
    onAction: () -> Unit = {},
    percent: Int? = null
) {
    val context = LocalContext.current
    val colors = LocalZenColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, colors.divider, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        Text(title, color = colors.text, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
        Text(
            body,
            color = colors.muted,
            fontSize = 14.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        if (percent != null) UpdateProgress(percent)
        if (action != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                ZenLink("Not now", muted = true) { UpdateChecker.dismiss(context) }
                ZenLink(action, onClick = onAction)
            }
        }
    }
}

@Composable
private fun UpdateProgress(percent: Int) {
    val colors = LocalZenColors.current
    LinearProgressIndicator(
        progress = { percent.coerceIn(0, 100) / 100f },
        color = colors.text,
        trackColor = colors.divider,
        modifier = Modifier.fillMaxWidth().padding(8.dp)
    )
}

/** The "App updates" part of Settings. */
@Composable
fun UpdateRows(state: UpdateState) {
    val context = LocalContext.current
    val check = { UpdateChecker.checkNow(context) }
    val update = { UpdateChecker.startUpdate(context) }

    BodyText("Installed: ${UpdateChecker.currentVersion}")
    when (state) {
        UpdateState.NotSetUp -> BodyText("Updates aren't set up in this version.")
        UpdateState.Idle -> ZenLink("Check for updates", onClick = check)
        UpdateState.Checking -> BodyText("Checking…")
        UpdateState.UpToDate -> {
            BodyText("You have the latest version.")
            ZenLink("Check again", onClick = check)
        }
        is UpdateState.Available -> {
            if (state.prerelease) BodyText("This is a test build.")
            if (state.notes.isNotBlank()) BodyText(state.notes)
            ZenLink("Install version ${state.version}", onClick = update)
        }
        is UpdateState.NeedsInstallPermission -> {
            BodyText(INSTALL_PERMISSION_TEXT)
            ZenLink("Update", onClick = update)
        }
        is UpdateState.Downloading -> {
            BodyText("Downloading version ${state.version}, ${state.percent}%")
            UpdateProgress(state.percent)
        }
        is UpdateState.ReadyToInstall -> {
            BodyText("Downloaded. Android will ask you to confirm.")
            ZenLink("Install version ${state.version}", onClick = update)
        }
        is UpdateState.Failed -> {
            BodyText(state.message)
            ZenLink("Try again", onClick = if (state.version != null) update else check)
        }
    }
}
