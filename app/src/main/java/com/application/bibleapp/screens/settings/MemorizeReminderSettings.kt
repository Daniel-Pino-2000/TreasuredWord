package com.application.bibleapp.screens.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.application.bibleapp.R
import com.application.bibleapp.components.GroupedDivider
import com.application.bibleapp.components.GroupedRow
import com.application.bibleapp.components.GroupedSection
import com.application.bibleapp.components.GroupedSwitchRow
import com.application.bibleapp.viewmodel.BibleViewModel

/**
 * Settings' Memorize section (#464): the evening reminder when today's verse to memorize is due,
 * with its time, next to the daily verse reminder and built the same way.
 */
@Composable
internal fun MemorizeReminderSettings(bibleViewModel: BibleViewModel) {
    val context = LocalContext.current
    val enabled by bibleViewModel.memorizeReminderEnabled.collectAsState()
    val time by bibleViewModel.memorizeReminderTime.collectAsState()
    // Saveable so recreating the activity doesn't close the picker (#231).
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) bibleViewModel.setMemorizeReminderEnabled(true) }
    val delivery = rememberReminderDelivery()

    GroupedSection(title = stringResource(R.string.label_memorize)) {
        GroupedSwitchRow(
            title = stringResource(R.string.settings_memorize_reminder),
            subtitle = stringResource(R.string.settings_memorize_reminder_subtitle),
            icon = Icons.Outlined.School,
            checked = enabled,
            onCheckedChange = { checked ->
                if (checked && needsNotificationPermission(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    bibleViewModel.setMemorizeReminderEnabled(checked)
                }
            }
        )
        if (enabled) {
            GroupedDivider()
            GroupedRow(
                title = stringResource(R.string.settings_reminder_time),
                icon = Icons.Outlined.Schedule,
                value = formatNotificationTime(context, time.hour, time.minute),
                onClick = { showTimePicker = true }
            )
            ReminderDeliveryRows(delivery)
        }
    }

    if (showTimePicker) {
        ReminderTimeDialog(
            hour = time.hour,
            minute = time.minute,
            onConfirm = { hour, minute -> bibleViewModel.setMemorizeReminderTime(hour, minute) },
            onDismiss = { showTimePicker = false }
        )
    }
}

/**
 * The one-time offer after the first passage is added to Memorize (#464). Shown wherever the
 * person is (the reader or the Memorize tab), so it lives at the app's top level. "Turn on" asks
 * for notification permission first on Android 13+, as Settings' switch does.
 */
@Composable
fun MemorizeReminderOffer(bibleViewModel: BibleViewModel) {
    val show by bibleViewModel.showMemorizeReminderOffer.collectAsState()
    val context = LocalContext.current
    val time by bibleViewModel.memorizeReminderTime.collectAsState()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) bibleViewModel.setMemorizeReminderEnabled(true) }
    if (!show) return
    AlertDialog(
        onDismissRequest = { bibleViewModel.dismissMemorizeReminderOffer() },
        title = { Text(stringResource(R.string.memorize_reminder_offer_title)) },
        text = {
            Text(stringResource(R.string.memorize_reminder_offer_text, formatNotificationTime(context, time.hour, time.minute)))
        },
        confirmButton = {
            TextButton(onClick = {
                bibleViewModel.dismissMemorizeReminderOffer()
                if (needsNotificationPermission(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    bibleViewModel.setMemorizeReminderEnabled(true)
                }
            }) { Text(stringResource(R.string.daily_wallpaper_turn_on)) }
        },
        dismissButton = {
            TextButton(onClick = { bibleViewModel.dismissMemorizeReminderOffer() }) {
                Text(stringResource(R.string.memorize_reminder_not_now))
            }
        }
    )
}
