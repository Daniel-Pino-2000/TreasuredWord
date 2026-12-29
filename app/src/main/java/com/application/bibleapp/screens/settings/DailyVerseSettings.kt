package com.application.bibleapp.screens.settings

import androidx.compose.ui.graphics.vector.ImageVector
import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.RadioButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.application.bibleapp.ui.theme.Spacing
import com.application.bibleapp.ui.theme.VerseImageStyle
import com.application.bibleapp.verseimage.ImageStyleSetting
import com.application.bibleapp.verseimage.VerseImageSaving
import com.application.bibleapp.verseimage.WallpaperTarget
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.application.bibleapp.components.GroupedRow
import com.application.bibleapp.components.GroupedSwitchRow
import com.application.bibleapp.ui.theme.isCompactHeight
import com.application.bibleapp.viewmodel.BibleViewModel
import com.application.bibleapp.R
import androidx.compose.ui.res.stringResource
import java.util.Calendar

/**
 * The daily verse reminder: its switch and, while it's on, its time. One entry in the Reminders
 * card (#598), beside Memorize's, so each time stays with its own switch.
 */
@Composable
internal fun dailyVerseReminderRow(bibleViewModel: BibleViewModel): SettingsRow {
    val context = LocalContext.current
    val enabled by bibleViewModel.notificationEnabled.collectAsState()
    val time by bibleViewModel.notificationTime.collectAsState()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) bibleViewModel.setNotificationEnabled(true) }
    return reminderRow(
        key = "daily_verse_reminder",
        title = stringResource(R.string.settings_daily_reminder),
        subtitle = stringResource(R.string.settings_daily_reminder_subtitle),
        icon = Icons.Outlined.NotificationsActive,
        enabled = enabled,
        hour = time.hour,
        minute = time.minute,
        onEnabledChange = { checked ->
            if (checked && needsNotificationPermission(context)) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                bibleViewModel.setNotificationEnabled(checked)
            }
        },
        onTimeChange = { hour, minute -> bibleViewModel.setNotificationTime(hour, minute) }
    )
}

/** A reminder's switch with its time under it, no line between them: they're one setting (#598). */
@Composable
internal fun reminderRow(
    key: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    onEnabledChange: (Boolean) -> Unit,
    onTimeChange: (Int, Int) -> Unit
): SettingsRow {
    // Saveable so recreating the activity doesn't close the picker (#231).
    var showTimePicker by key(key) { rememberSaveable { mutableStateOf(false) } }
    if (showTimePicker) {
        ReminderTimeDialog(hour = hour, minute = minute, onConfirm = onTimeChange, onDismiss = { showTimePicker = false })
    }
    val timeTitle = stringResource(R.string.settings_reminder_time)
    return SettingsRow(key, listOfNotNull(title, subtitle, timeTitle.takeIf { enabled })) {
        GroupedSwitchRow(
            title = title,
            subtitle = subtitle,
            icon = icon,
            checked = enabled,
            onCheckedChange = onEnabledChange
        )
        if (enabled) {
            GroupedRow(
                title = timeTitle,
                icon = Icons.Outlined.Schedule,
                value = formatNotificationTime(LocalContext.current, hour, minute),
                onClick = { showTimePicker = true }
            )
        }
    }
}

/**
 * The daily verse wallpaper (#257), its own card since #598. Empty where the phone doesn't let
 * apps change the wallpaper.
 */
@Composable
internal fun wallpaperRows(bibleViewModel: BibleViewModel): List<SettingsRow> {
    val context = LocalContext.current
    val dailyWallpaper by bibleViewModel.dailyWallpaper.collectAsState()
    val canSetWallpaper = remember { VerseImageSaving.canSetWallpaper(context) }
    var wallpaperDialog by rememberSaveable { mutableStateOf(WallpaperDialog.NONE) }

    when (wallpaperDialog) {
        WallpaperDialog.NONE -> Unit
        WallpaperDialog.CONFIRM -> AlertDialog(
            onDismissRequest = { wallpaperDialog = WallpaperDialog.NONE },
            title = { Text(stringResource(R.string.daily_wallpaper_confirm_title)) },
            text = { Text(stringResource(R.string.daily_wallpaper_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    wallpaperDialog = WallpaperDialog.NONE
                    bibleViewModel.updateDailyWallpaper(dailyWallpaper.copy(enabled = true))
                }) { Text(stringResource(R.string.daily_wallpaper_turn_on)) }
            },
            dismissButton = {
                TextButton(onClick = { wallpaperDialog = WallpaperDialog.NONE }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
        WallpaperDialog.TARGET -> ChoiceDialog(
            title = stringResource(R.string.settings_daily_wallpaper_where),
            choices = WallpaperTarget.entries.map { it to stringResource(it.labelRes()) },
            selected = dailyWallpaper.target,
            onChoose = { target ->
                wallpaperDialog = WallpaperDialog.NONE
                bibleViewModel.updateDailyWallpaper(dailyWallpaper.copy(target = target))
            },
            onDismiss = { wallpaperDialog = WallpaperDialog.NONE }
        )
    }

    if (!canSetWallpaper) return emptyList()
    val title = stringResource(R.string.settings_daily_wallpaper)
    val subtitle = stringResource(
        if (dailyWallpaper.enabled) R.string.settings_daily_wallpaper_subtitle_on
        else R.string.settings_daily_wallpaper_subtitle_off
    )
    return buildList {
        add(SettingsRow("daily_wallpaper", listOf(title, subtitle)) {
            GroupedSwitchRow(
                title = title,
                subtitle = subtitle,
                icon = Icons.Outlined.Wallpaper,
                checked = dailyWallpaper.enabled,
                onCheckedChange = { checked ->
                    // Turning it on replaces the wallpaper, so it asks first.
                    if (checked) {
                        wallpaperDialog = WallpaperDialog.CONFIRM
                    } else {
                        bibleViewModel.updateDailyWallpaper(dailyWallpaper.copy(enabled = false))
                    }
                }
            )
        })
        if (dailyWallpaper.enabled) {
            add(settingsRow(
                key = "wallpaper_where",
                title = stringResource(R.string.settings_daily_wallpaper_where),
                icon = Icons.Outlined.Smartphone,
                value = stringResource(dailyWallpaper.target.labelRes()),
                onClick = { wallpaperDialog = WallpaperDialog.TARGET }
            ))
        }
    }
}

/**
 * Image style (#597): how Home's verse card and the daily wallpaper look, and the style shared
 * images start with. In the Look card, so it's there with the wallpaper off, or on a phone that
 * doesn't let apps change it.
 */
@Composable
internal fun imageStyleRow(bibleViewModel: BibleViewModel): SettingsRow {
    val setting by bibleViewModel.imageStyle.collectAsState()
    val palette by bibleViewModel.themePalette.collectAsState()
    var choosing by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_image_style)
    val themeStyleName = stringResource(VerseImageStyle.forPalette(palette).labelRes)
    if (choosing) {
        ChoiceDialog(
            title = title,
            choices = ImageStyleSetting.all.map { choice ->
                choice to when (choice) {
                    ImageStyleSetting.ThemeStyle -> stringResource(R.string.settings_image_style_from_theme, themeStyleName)
                    ImageStyleSetting.MatchTheme -> stringResource(R.string.verse_image_style_match_theme)
                    is ImageStyleSetting.Fixed -> stringResource(choice.style.labelRes)
                }
            },
            selected = setting,
            onChoose = {
                choosing = false
                bibleViewModel.setImageStyle(it)
            },
            onDismiss = { choosing = false }
        )
    }
    return settingsRow(
        key = "image_style",
        title = title,
        subtitle = stringResource(R.string.settings_image_style_subtitle),
        icon = Icons.Outlined.Image,
        value = when (val current = setting) {
            ImageStyleSetting.ThemeStyle -> themeStyleName
            ImageStyleSetting.MatchTheme -> stringResource(R.string.verse_image_style_match_theme)
            is ImageStyleSetting.Fixed -> stringResource(current.style.labelRes)
        },
        onClick = { choosing = true }
    )
}

/** Whether reminders can arrive on time: battery optimization and background restriction. */
internal class ReminderDelivery(val batteryUnrestricted: Boolean, val backgroundRestricted: Boolean)

/**
 * Passive nudge, not an automatic system prompt: Play policy reserves the "ignore battery
 * optimizations" dialog for apps whose core function needs guaranteed background execution,
 * which a devotional reminder isn't. The rows just point at the OS's own App Info screen, and
 * this is re-checked on resume so they disappear on their own once that's turned on there.
 *
 * Background restriction is a separate, stricter OS toggle ("Restrict background usage" in App
 * Info, or an OEM's own "sleeping apps" on top of it): when set, WorkManager's queued jobs don't
 * run until the app is opened again — "the reminder works while the app is open, never once it's
 * closed", this app's actual reported symptom.
 */
@Composable
internal fun rememberReminderDelivery(): ReminderDelivery {
    val context = LocalContext.current
    var delivery by remember { mutableStateOf(readReminderDelivery(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) delivery = readReminderDelivery(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return delivery
}

private fun readReminderDelivery(context: Context) =
    ReminderDelivery(isIgnoringBatteryOptimizations(context), isBackgroundRestricted(context))

/** "Reminders arriving late?" (or the stronger background-restricted warning), once for both
 *  reminders while either is on; null when nothing holds them back. */
@Composable
internal fun reminderDeliveryRow(): SettingsRow? {
    val context = LocalContext.current
    val delivery = rememberReminderDelivery()
    return when {
        delivery.backgroundRestricted -> settingsRow(
            key = "background_restricted",
            title = stringResource(R.string.settings_background_restricted),
            subtitle = stringResource(R.string.settings_background_restricted_subtitle),
            icon = Icons.Outlined.BatteryAlert,
            isWarning = true,
            onClick = { openAppSettings(context) }
        )
        !delivery.batteryUnrestricted -> settingsRow(
            key = "reminders_late",
            title = stringResource(R.string.settings_reminders_late),
            subtitle = stringResource(R.string.settings_reminders_late_subtitle),
            icon = Icons.Outlined.BatteryAlert,
            onClick = { openAppSettings(context) }
        )
        else -> null
    }
}

/** A reminder's time picker; [onConfirm] gets the chosen hour and minute, then it closes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReminderTimeDialog(hour: Int, minute: Int, onConfirm: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val pickerState = rememberTimePickerState(
        initialHour = hour,
        initialMinute = minute,
        is24Hour = DateFormat.is24HourFormat(context)
    )
    val confirm = {
        onConfirm(pickerState.hour, pickerState.minute)
        onDismiss()
    }
    if (isCompactHeight()) {
        // Landscape: TimeInput opens the keyboard at once and only ~110 dp stays above it, so
        // buttons under the field were hidden (#526). Put OK and Cancel beside the field, in a
        // scrolling row, so they stay in the part of the dialog the keyboard leaves visible.
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(
                    modifier = Modifier
                        .padding(Spacing.md)
                        .verticalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    TimeInput(state = pickerState)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                        TextButton(onClick = confirm) { Text(stringResource(R.string.action_ok)) }
                    }
                }
            }
        }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = confirm) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
        text = {
            // The clock dial is 256 dp tall, too much for a landscape phone (#232, handled above).
            TimePicker(state = pickerState)
        }
    )
}

/** Whether a reminder switch turned on must first ask for POST_NOTIFICATIONS (Android 13+). */
internal fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

/** "8:05 AM" or "08:05", per the device's 12/24-hour setting and the app language — the
 *  platform's own time format, so the AM/PM marker is translated too. */
internal fun formatNotificationTime(context: Context, hour: Int, minute: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
    }
    return DateFormat.getTimeFormat(context).format(time.time)
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}

/** API 28+ only; below that OS-level background restriction doesn't exist as a user toggle. */
private fun isBackgroundRestricted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    return activityManager.isBackgroundRestricted
}

/** Opens this app's own App Info screen (has a "Battery" entry on every OEM skin) rather
 *  than requesting ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS directly — the user takes
 *  the final step themselves instead of the app auto-prompting for the exemption. */
private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
    }
    context.startActivity(intent)
}

/** Which daily-wallpaper dialog is open (#257). Saveable, so rotating keeps it open. */
private enum class WallpaperDialog { NONE, CONFIRM, TARGET }

private fun WallpaperTarget.labelRes(): Int = when (this) {
    WallpaperTarget.HOME -> R.string.wallpaper_target_home
    WallpaperTarget.LOCK -> R.string.wallpaper_target_lock
    WallpaperTarget.BOTH -> R.string.wallpaper_target_both
}

/** A titled list of radio choices; picking one closes it. Scrolls, for landscape. */
@Composable
private fun <T> ChoiceDialog(
    title: String,
    choices: List<Pair<T, String>>,
    selected: T,
    onChoose: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                choices.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onChoose(value) }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = Spacing.md)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
