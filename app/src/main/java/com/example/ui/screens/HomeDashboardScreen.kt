package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.alarm.AlarmScheduler
import com.example.alarm.PermissionHelper
import com.example.data.local.AlarmEntity
import com.example.i18n.LocalAppStrings
import com.example.ui.components.GlassCard
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    alarms: List<AlarmEntity>,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Int) -> Unit,
    onToggleAlarm: (AlarmEntity, Boolean) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit,
    onTestAlarm: (AlarmEntity) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalAppStrings.current
    val ext = LocalExtendedColors.current

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var permStatus by remember { mutableStateOf(PermissionHelper.checkStatus(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permStatus = PermissionHelper.checkStatus(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permStatus = PermissionHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val nextTriggerMillis = remember(alarms, nowMillis) {
        alarms.filter { it.enabled }
            .mapNotNull { AlarmScheduler.computeNextTriggerMillis(it, nowMillis) }
            .minOrNull()
    }

    val timeString = remember(nowMillis) {
        SimpleDateFormat("hh:mm", Locale.getDefault()).format(Date(nowMillis))
    }
    val secondsString = remember(nowMillis) {
        SimpleDateFormat(":ss", Locale.getDefault()).format(Date(nowMillis))
    }
    val amPmString = remember(nowMillis) {
        SimpleDateFormat("a", Locale.getDefault()).format(Date(nowMillis)).uppercase(Locale.getDefault())
    }
    val dateString = remember(nowMillis) {
        SimpleDateFormat("EEE, MMM d • yyyy", Locale.getDefault()).format(Date(nowMillis))
    }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .testTag("home_alarm_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.accentSecondary
                        )
                        Text(
                            text = "Dashboard",
                            style = MaterialTheme.typography.headlineLarge
                        )
                    }
                    PillChip(
                        label = "${alarms.count { it.enabled }} Active",
                        icon = Icons.Rounded.Alarm
                    )
                }
            }

            // Live Cosmic Clock Hero Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlightBorder = true
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = timeString,
                                style = MaterialTheme.typography.displayLarge
                            )
                            Column(modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)) {
                                Text(
                                    text = amPmString,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ext.accentSecondary
                                )
                                Text(
                                    text = secondsString,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ext.accentSecondary
                                )
                            }
                        }
                        Text(
                            text = dateString,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val countdownText = if (nextTriggerMillis != null) {
                            "${strings.nextAlarmPrefix} ${AlarmScheduler.formatDurationDelta(nextTriggerMillis - nowMillis)}"
                        } else {
                            strings.noUpcomingAlarms
                        }
                        PillChip(
                            label = countdownText,
                            icon = Icons.Rounded.Schedule,
                            containerColor = if (nextTriggerMillis != null) {
                                ext.accentPrimary.copy(alpha = 0.22f)
                            } else {
                                ext.glassBorder.copy(alpha = 0.25f)
                            }
                        )
                    }
                }
            }

            // Android 13/14 Permission Health Banner
            if (!permStatus.allOptimal) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = null,
                                    tint = ext.warning
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Complete Reliability Setup",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Some system permissions are disabled. Enable them so alarms ring loudly even when the screen is off or locked.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!permStatus.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    TextButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                        Text("Allow Notifications")
                                    }
                                }
                                if (!permStatus.exactAlarmsAllowed) {
                                    TextButton(onClick = { PermissionHelper.openExactAlarmSettings(context) }) {
                                        Text("Exact Alarms")
                                    }
                                }
                                if (!permStatus.fullScreenIntentAllowed) {
                                    TextButton(onClick = { PermissionHelper.openFullScreenIntentSettings(context) }) {
                                        Text("Full-Screen (Screen Off)")
                                    }
                                }
                                if (!permStatus.batteryOptimizationIgnored) {
                                    TextButton(onClick = { PermissionHelper.openBatteryOptimizationSettings(context) }) {
                                        Text("Unrestricted Battery")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (alarms.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = ext.accentSecondary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "No Alarms Yet",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Tap + to create a strict mission alarm.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(alarms, key = { it.id }) { alarm ->
                    AlarmRowCard(
                        alarm = alarm,
                        onClick = { onEditAlarm(alarm.id) },
                        onToggle = { enabled -> onToggleAlarm(alarm, enabled) },
                        onTest = { onTestAlarm(alarm) },
                        onDelete = { onDeleteAlarm(alarm) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onAddAlarm,
            containerColor = ext.accentPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_alarm_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = strings.addAlarm
            )
        }
    }
}

@Composable
private fun AlarmRowCard(
    alarm: AlarmEntity,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val mission = alarm.missionEnum()

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alarm_card_${alarm.id}"),
        highlightBorder = alarm.enabled,
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val (time12, period) = AlarmScheduler.format12HourTime(alarm.hour, alarm.minute)
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = time12,
                            style = MaterialTheme.typography.displayMedium,
                            color = if (alarm.enabled) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                        Text(
                            text = period,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (alarm.enabled) ext.accentSecondary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Text(
                        text = "${alarm.label} • ${AlarmScheduler.formatRepeatSummary(alarm.repeatDaysMask)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("alarm_switch_${alarm.id}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillChip(
                        label = mission.title,
                        containerColor = ext.accentSecondary.copy(alpha = 0.16f),
                        contentColor = ext.accentSecondary
                    )
                    if (alarm.vibrate) {
                        Icon(
                            imageVector = Icons.Rounded.Vibration,
                            contentDescription = "Vibration enabled",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Alarm volume",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTest,
                        modifier = Modifier.testTag("test_alarm_btn_${alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Test alarm & mission",
                            tint = ext.accentSecondary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_alarm_btn_${alarm.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete alarm",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
