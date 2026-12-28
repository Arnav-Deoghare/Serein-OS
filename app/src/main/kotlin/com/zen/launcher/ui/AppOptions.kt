package com.zen.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zen.launcher.data.AppItem
import com.zen.launcher.data.ZenStore

/** Long-press menu for one app. */
@Composable
fun AppOptionsDialog(app: AppItem, store: ZenStore, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = LocalZenColors.current
    var renaming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(store.nameOf(app)) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = colors.surface) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text(
                    store.nameOf(app),
                    color = colors.text,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(8.dp)
                )
                if (renaming) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text("Name") },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )
                    BodyText("Leave it empty to go back to “${app.label}”.")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        ZenLink("cancel", muted = true) { renaming = false }
                        ZenLink("save") {
                            store.rename(app.packageName, if (name.trim() == app.label) "" else name)
                            onDismiss()
                        }
                    }
                } else {
                    val row = Modifier.fillMaxWidth()
                    if (app.packageName in store.homeApps) {
                        ZenLink("Remove from home", row) {
                            store.setOnHome(app.packageName, false)
                            onDismiss()
                        }
                    } else {
                        ZenLink("Add to home", row) {
                            store.setOnHome(app.packageName, true)
                            onDismiss()
                        }
                    }
                    ZenLink("Rename", row) { renaming = true }
                    if (store.pauseEnabled) {
                        SwitchRow(
                            label = "Pause before opening",
                            checked = store.isPaused(app),
                            onChange = { store.setPaused(app.packageName, it) }
                        )
                    }
                    ZenLink("App info and uninstall", row) {
                        onDismiss()
                        context.openAppInfo(app.packageName)
                    }
                }
            }
        }
    }
}
