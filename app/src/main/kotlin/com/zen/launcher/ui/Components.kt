package com.zen.launcher.ui

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.zen.launcher.data.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Smallest comfortable touch target. */
val TouchTarget = 48.dp

@Composable
fun ZenLink(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    muted: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalZenColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = TouchTarget)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text, color = if (muted) colors.muted else colors.text, fontSize = fontSize)
    }
}

@Composable
fun ScreenTitle(title: String, onBack: (() -> Unit)? = null) {
    val colors = LocalZenColors.current
    Column {
        if (onBack != null) {
            ZenLink("‹  back", muted = true, onClick = onBack)
        }
        Text(
            title,
            color = colors.text,
            fontSize = 30.sp,
            fontWeight = FontWeight.Light,
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .semantics { heading() }
        )
    }
}

@Composable
fun SectionTitle(title: String) {
    Text(
        title,
        color = LocalZenColors.current.muted,
        fontSize = 14.sp,
        modifier = Modifier
            .padding(start = 8.dp, end = 8.dp, top = 28.dp, bottom = 6.dp)
            .semantics { heading() }
    )
}

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = LocalZenColors.current.muted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
    icon: (@Composable () -> Unit)? = null
) {
    val colors = LocalZenColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.invoke()
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, color = colors.text, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, color = colors.muted, fontSize = 13.sp)
        }
        ZenSwitch(checked, enabled)
    }
}

/** Shows the state only. The row around it handles taps, so the whole row is one target. */
@Composable
fun ZenSwitch(checked: Boolean, enabled: Boolean = true) {
    val colors = LocalZenColors.current
    Switch(
        checked = checked,
        onCheckedChange = null,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.bg,
            checkedTrackColor = colors.text,
            uncheckedThumbColor = colors.muted,
            uncheckedTrackColor = colors.bg,
            uncheckedBorderColor = colors.muted
        )
    )
}

@Composable
fun NavRow(label: String, detail: String, onClick: () -> Unit) {
    val colors = LocalZenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text("$detail  ›", color = colors.muted, fontSize = 14.sp)
    }
}

/** A row of choices where exactly one is selected. */
@Composable
fun <T> ChoiceRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    val colors = LocalZenColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) colors.text else colors.divider, shape)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(option) }
                    .heightIn(min = TouchTarget),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label(option),
                    color = if (isSelected) colors.text else colors.muted,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onGo: () -> Unit = {}
) {
    val colors = LocalZenColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Search apps", color = colors.muted) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.muted,
            unfocusedBorderColor = colors.divider,
            cursorColor = colors.text,
            focusedTextColor = colors.text,
            unfocusedTextColor = colors.text
        )
    )
}

/** An app name that opens on tap and shows its options on long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LaunchRow(
    app: AppItem,
    name: String,
    countdown: Int?,
    showIcon: Boolean,
    fontSize: TextUnit,
    onOpen: () -> Unit,
    onOptions: () -> Unit
) {
    val colors = LocalZenColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = "App options",
                onLongClick = onOptions,
                onClickLabel = "Open",
                onClick = onOpen
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIcon) AppIcon(app.packageName, 28.dp)
        Text(
            name,
            color = colors.text,
            fontSize = fontSize,
            fontWeight = FontWeight.Light,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (countdown != null) {
            Text("opening in $countdown", color = colors.muted, fontSize = 14.sp)
        }
    }
}

/** The app's icon with space after it. Stays empty if the app was just removed. */
@Composable
fun AppIcon(packageName: String, size: Dp) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96) }.getOrNull()
        }
    }
    Box(Modifier.size(size)) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.size(size)) }
    }
    Spacer(Modifier.width(14.dp))
}
